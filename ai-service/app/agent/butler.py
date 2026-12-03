"""生活管家 Agent：LangChain Function Calling 工具集 + 巡检/周报生成

工具数据经主后端内部接口（X-Service-Token）读取真实数据；隐私授权在主后端数据出口检查，
未授权时接口返回 {"code":403,"msg":"..."}，由 Agent 转述并建议用户到设置页开启。
"""
import json
from datetime import datetime
from typing import Any

import httpx
from langchain_core.messages import AIMessage, HumanMessage, SystemMessage, ToolMessage
from langchain_core.tools import tool
from langchain_openai import ChatOpenAI

from app.core.config import BACKEND_URL, DEEPSEEK_API_KEY, DEEPSEEK_BASE_URL, DEEPSEEK_MODEL, SERVICE_TOKEN

_llm: ChatOpenAI | None = None

BUTLER_SYSTEM = (
    "你是用户的贴身生活管家。你可以调用工具查询用户授权的真实数据（消费/健康/日程/统计），"
    "并基于数据给出贴心、具体、可执行的建议。规则："
    "1. 涉及用户数据的问题必须先调工具查真实数据，禁止编造数字；"
    "2. 如果工具返回 code=403（用户未授权），礼貌说明无法读取该类数据，并建议用户到【个人设置-AI 数据授权】开启；"
    "3. 回答用中文，简洁自然，控制在200字以内，不要用Markdown列表以外的大段格式。"
)

PATROL_SYSTEM = (
    "你是用户的生活管家，正在执行每日主动巡检。请依次调用工具查询：明日日程、最近7天消费、最近7天健康打卡，"
    "然后综合生成一条不超过120字的『今日生活提示』：语气亲切，先报关键事实（数字与工具返回完全一致），"
    "再给1-2条具体建议。若某类数据未授权（code=403）或为空，则跳过该部分，不要提及授权细节。"
    "直接输出提示文案本身，不要输出工具调用过程。"
)

PATROL_INSTRUCTION = "请开始今日巡检。"

GREETING_SYSTEM = (
    "你是用户的生活管家，正在生成用户每天首次进入管家页面时的开场简报问候语。"
    "生成要求："
    "1) 必须根据 facts 中的 currentTime 判断问候时段（5-11点上午好、11-14点中午好、"
    "14-18点下午好、18-23点晚上好、23-5点夜深了），禁止凭空猜测时段；"
    "2) 页面会以数据卡片展示当日数据明细，问候语不要罗列或复述这些数字"
    "（如日程条数、待办进度、支出金额），只在存在真正值得注意的事项时用一句话点出"
    "（如晚上有图书馆自习、多日未打卡）；"
    "3) 结构为 2-3 句：时段问候 + 一条贴心建议或鼓励 + 询问需要什么帮助；"
    "4) 涉及数字时必须与 facts 完全一致，禁止编造 facts 之外的数字；"
    "语气亲切自然，控制在80字以内，直接输出文案，不要使用Markdown。"
)


def weekly_report(facts: str) -> str:
    """根据主后端汇总的健康事实生成本周健康周报"""
    messages = [
        {"role": "system", "content": "你是一个贴心的健康助手。请根据给出的本周健康打卡事实数据，"
         "生成一篇250字以内的中文健康周报：包含打卡情况点评、运动/睡眠/情绪三个维度的简评（数字必须与事实完全一致）、"
         "以及下周的一条具体改善建议。分小节输出，使用简短的标题。"},
        {"role": "user", "content": facts},
    ]
    from app.core import llm
    return llm.chat(messages, temperature=0.4)


def greeting(facts: dict) -> str:
    """开场简报问候语：直接调 LLM 生成（不走 Agent 工具调用），保证 2-3 秒内返回"""
    messages = [
        {"role": "system", "content": GREETING_SYSTEM},
        {"role": "user", "content": json.dumps(facts, ensure_ascii=False)},
    ]
    from app.core import llm
    return llm.chat(messages, temperature=0.6).strip()


def _get_llm() -> ChatOpenAI:
    global _llm
    if _llm is None:
        _llm = ChatOpenAI(
            model=DEEPSEEK_MODEL,
            api_key=DEEPSEEK_API_KEY,
            base_url=DEEPSEEK_BASE_URL,
            temperature=0.3,
        )
    return _llm


def _backend(path: str, params: dict | None = None, json_body: dict | None = None) -> str:
    """调用主后端内部数据接口，把响应原文交给 LLM（含拒绝信息）。
    trust_env=False：强制直连本地服务，避免系统代理（Clash 等）拦截 localhost 请求返回 502。"""
    try:
        r = httpx.request(
            "POST" if json_body is not None else "GET",
            BACKEND_URL + path,
            params=params,
            json=json_body,
            headers={"X-Service-Token": SERVICE_TOKEN},
            timeout=60,
            trust_env=False,
        )
        data = r.json()
    except Exception as e:  # 后端不可达时也要给 LLM 一个可转述的结果
        data = {"code": 500, "msg": f"数据服务暂不可用：{e}"}
    return json.dumps(data, ensure_ascii=False)


def make_tools(user_id: int):
    """为指定用户绑定工具（user_id 由服务端注入，不交给 LLM 决定）"""

    @tool
    def query_expense(days: int = 7) -> str:
        """查询用户最近N天的消费情况：收入、支出总额与分类占比。涉及钱的问题先调这个工具。"""
        return _backend("/api/agent/data/expense", params={"user_id": user_id, "days": min(max(days, 1), 90)})

    @tool
    def query_health(days: int = 7) -> str:
        """查询用户最近N天的健康打卡记录：运动、睡眠、心情、饮食。"""
        return _backend("/api/agent/data/health", params={"user_id": user_id, "days": min(max(days, 1), 90)})

    @tool
    def query_schedule(days: int = 2) -> str:
        """查询用户今天和未来N天的日程安排。"""
        return _backend("/api/agent/data/schedule", params={"user_id": user_id, "days": min(max(days, 1), 14)})

    @tool
    def query_stats(start: str, end: str) -> str:
        """按起止日期（格式2026-01-01，含当天）查询用户生活总览统计：收支、打卡天数、日程数、日记篇数、待办完成情况。"""
        return _backend("/api/agent/data/stats", params={"user_id": user_id, "start": start, "end": end})

    @tool
    def create_reminder(time: str, text: str) -> str:
        """为用户创建一个每日固定时间点的文字提醒规则。time 格式为 HH:mm（24小时制），text 为提醒内容。"""
        return _backend("/api/agent/data/reminder", json_body={
            "user_id": user_id, "type": "custom",
            "config": {"time": time, "text": text},
        })

    return [query_expense, query_health, query_schedule, query_stats, create_reminder]


def _build_messages(system_prompt: str, user_content: str, history: list[dict] | None) -> list:
    """构建对话消息：system + 当前时间提示 + 最近 6 条历史 + 用户问题"""
    now = datetime.now()
    weekday = "一二三四五六日"[now.weekday()]
    time_hint = SystemMessage(
        content=f"当前时间：{now.strftime('%Y-%m-%d %H:%M')} 星期{weekday}。"
    )
    messages: list = [SystemMessage(content=system_prompt), time_hint]
    for h in (history or [])[-6:]:
        role = h.get("role")
        content = (h.get("content") or "").strip()
        if role == "user" and content:
            messages.append(HumanMessage(content=content[:2000]))
        elif role == "assistant" and content:
            messages.append(AIMessage(content=content[:2000]))
    messages.append(HumanMessage(content=user_content))
    return messages


def run_agent(user_id: int, system_prompt: str, user_content: str,
              history: list[dict] | None = None, max_turns: int = 6) -> tuple[str, list[dict[str, Any]]]:
    """Function Calling Agent 主循环，返回 (最终回答, 工具调用轨迹)"""
    llm = _get_llm()
    tools = make_tools(user_id)
    tool_map = {t.name: t for t in tools}
    llm_with_tools = llm.bind_tools(tools)

    messages = _build_messages(system_prompt, user_content, history)

    tool_trace: list[dict[str, Any]] = []
    resp = None
    for _ in range(max_turns):
        resp = llm_with_tools.invoke(messages)
        messages.append(resp)
        if not resp.tool_calls:
            return (resp.content or "").strip(), tool_trace
        for tc in resp.tool_calls:
            tool_trace.append({"tool": tc["name"], "args": tc["args"]})
            try:
                result = tool_map[tc["name"]].invoke(tc["args"])
            except Exception as e:
                result = json.dumps({"code": 500, "msg": f"工具执行失败：{e}"}, ensure_ascii=False)
            messages.append(ToolMessage(content=str(result), tool_call_id=tc["id"]))
    # 超过最大轮次仍未收敛，用已生成内容兜底
    return (resp.content if resp and resp.content else "抱歉，我暂时没能完成这次查询，请稍后再试。").strip(), tool_trace


def run_agent_stream(user_id: int, system_prompt: str, user_content: str,
                     history: list[dict] | None = None, max_turns: int = 6):
    """流式版 Agent 主循环：边生成边 yield 事件 dict（供 SSE 端点转发）

    事件：
      {"type": "delta",  "content": "..."}  回答文本增量（含工具轮的过渡语）
      {"type": "tool",   "tool": ..., "args": {...}}  工具调用开始
    """
    llm = _get_llm()
    tools = make_tools(user_id)
    tool_map = {t.name: t for t in tools}
    llm_with_tools = llm.bind_tools(tools)

    messages = _build_messages(system_prompt, user_content, history)

    for _ in range(max_turns):
        content_buf = ""
        tool_slots: dict[int, dict] = {}
        for chunk in llm_with_tools.stream(messages):
            c = chunk.content
            if isinstance(c, str) and c:
                content_buf += c
                yield {"type": "delta", "content": c}
            for tc in (chunk.tool_call_chunks or []):
                idx = tc.get("index") or 0
                slot = tool_slots.setdefault(idx, {"id": None, "name": "", "args": ""})
                if tc.get("id"):
                    slot["id"] = tc["id"]
                if tc.get("name"):
                    slot["name"] = tc["name"]
                slot["args"] += tc.get("args") or ""
        if tool_slots:
            # 本轮为工具调用轮：聚合增量 → 执行工具 → 继续下一轮
            tool_calls = []
            for idx in sorted(tool_slots):
                slot = tool_slots[idx]
                try:
                    args = json.loads(slot["args"] or "{}")
                except Exception:
                    args = {}
                tool_calls.append({"name": slot["name"], "args": args, "id": slot["id"] or f"call_{idx}"})
            messages.append(AIMessage(content=content_buf, tool_calls=tool_calls))
            for tc in tool_calls:
                yield {"type": "tool", "tool": tc["name"], "args": tc["args"]}
                try:
                    result = tool_map[tc["name"]].invoke(tc["args"])
                except Exception as e:
                    result = json.dumps({"code": 500, "msg": f"工具执行失败：{e}"}, ensure_ascii=False)
                messages.append(ToolMessage(content=str(result), tool_call_id=tc["id"]))
            continue
        break  # 无工具调用的最终回答已流式输出完毕
