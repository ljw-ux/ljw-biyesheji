"""API 路由"""
import json

from fastapi import APIRouter, Form, Header, HTTPException, UploadFile, File
from fastapi.responses import StreamingResponse
from pydantic import BaseModel

from app.agent import butler
from app.core.config import SERVICE_TOKEN
from app.core import embedding, llm
from app.rag import pipeline, splitter, vector_store

router = APIRouter(prefix="/api")


def check_service_token(token: str | None):
    if token != SERVICE_TOKEN:
        raise HTTPException(status_code=401, detail="服务令牌无效")


def sse_frame(event: str, data: dict) -> str:
    """构造一条 SSE 帧文本"""
    return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"


class RagChatRequest(BaseModel):
    user_id: int
    question: str
    history: list[dict] = []
    top_k: int = 5


class RagChatResponse(BaseModel):
    answer: str
    sources: list[dict]


@router.get("/health")
def health():
    """探活：检查模型、向量库、LLM 配置"""
    status = {"service": "ai-service", "status": "up", "embedding_model": None, "chroma": None}
    try:
        model = embedding.get_model()
        status["embedding_model"] = "bge-m3 loaded"
    except Exception as e:  # 模型加载失败不影响探活，只报状态
        status["embedding_model"] = f"error: {e}"
    try:
        status["chroma"] = f"ok ({vector_store.get_client().list_collections().__len__()} collections)"
    except Exception as e:
        status["chroma"] = f"error: {e}"
    return status


@router.post("/rag/chat", response_model=RagChatResponse)
def rag_chat(req: RagChatRequest, x_service_token: str | None = Header(default=None)):
    """学习助手问答（由主后端转发调用，携带会话历史上下文）"""
    check_service_token(x_service_token)
    return pipeline.rag_chat(req.user_id, req.question, req.history, req.top_k)


class PolishRequest(BaseModel):
    fact: str


class PolishResponse(BaseModel):
    text: str


@router.post("/polish", response_model=PolishResponse)
def polish(req: PolishRequest, x_service_token: str | None = Header(default=None)):
    """提醒文案润色：把结构化事实转为一句个性化的关心+建议（供生活管家/提醒模块调用）"""
    check_service_token(x_service_token)
    messages = [
        {"role": "system", "content": "你是一个贴心的生活管家。请根据给出的事实数据，"
         "用不超过60字的中文生成一句提醒文案：先温和指出问题，再给一条具体可执行的建议。"
         "严格要求：文案中的所有数字（天数、小时数、金额等）必须与事实数据完全一致，禁止修改或四舍五入。"
         "不要使用Markdown格式，直接输出文案。"},
        {"role": "user", "content": req.fact},
    ]
    try:
        text = llm.chat(messages, temperature=0.5)
    except Exception:
        text = ""
    return PolishResponse(text=text.strip())


@router.post("/rag/upload")
async def rag_upload(
    file: UploadFile = File(...),
    user_id: int = Form(...),
    doc_id: int = Form(...),
    x_service_token: str | None = Header(default=None),
):
    """上传学习资料：解析 → 切分 → 向量化 → 入库（user_id / doc_id 必填，由主后端指定）"""
    check_service_token(x_service_token)
    data = await file.read()
    text = splitter.parse_file(file.filename, data)
    if not text.strip():
        return {"doc_id": doc_id, "chunks": 0, "message": "未能解析出文本内容"}
    chunks = splitter.split_text(text)
    vectors = embedding.embed_texts(chunks)
    count = vector_store.add_chunks(user_id, doc_id, file.filename, chunks, vectors)
    return {"doc_id": doc_id, "chunks": count, "message": "ok"}


class RagDeleteRequest(BaseModel):
    user_id: int
    doc_id: int


@router.post("/rag/delete")
def rag_delete(req: RagDeleteRequest, x_service_token: str | None = Header(default=None)):
    """删除知识库文档：同步清理 Chroma 向量"""
    check_service_token(x_service_token)
    vector_store.delete_doc(req.user_id, req.doc_id)
    return {"ok": True}


class ButlerChatRequest(BaseModel):
    user_id: int
    question: str
    history: list[dict] = []


class ButlerPatrolRequest(BaseModel):
    user_id: int


class ButlerWeeklyRequest(BaseModel):
    user_id: int
    facts: str


@router.post("/butler/chat")
def butler_chat(req: ButlerChatRequest, x_service_token: str | None = Header(default=None)):
    """生活管家对话：LangChain Agent + Function Calling 查询真实数据回答"""
    check_service_token(x_service_token)
    answer, trace = butler.run_agent(req.user_id, butler.BUTLER_SYSTEM, req.question, req.history)
    return {"answer": answer, "tool_trace": trace}


@router.post("/butler/chat/stream")
def butler_chat_stream(req: ButlerChatRequest, x_service_token: str | None = Header(default=None)):
    """生活管家流式对话（SSE）：Agent 边调工具边生成，事件流 tool/delta/done/error"""
    check_service_token(x_service_token)

    def gen():
        answer_parts: list[str] = []
        trace: list[dict] = []
        try:
            for ev in butler.run_agent_stream(req.user_id, butler.BUTLER_SYSTEM, req.question, req.history):
                if ev["type"] == "delta":
                    answer_parts.append(ev["content"])
                elif ev["type"] == "tool":
                    trace.append({"tool": ev.get("tool"), "args": ev.get("args", {})})
                yield sse_frame(ev["type"], ev)
            yield sse_frame("done", {"answer": "".join(answer_parts).strip(), "tool_trace": trace})
        except Exception as e:
            yield sse_frame("error", {"message": str(e)})

    return StreamingResponse(gen(), media_type="text/event-stream",
                             headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"})


@router.post("/rag/chat/stream")
def rag_chat_stream(req: RagChatRequest, x_service_token: str | None = Header(default=None)):
    """学习助手流式问答（SSE）：先推检索引用 sources，再流式推送回答 delta"""
    check_service_token(x_service_token)

    def gen():
        try:
            context, sources = pipeline.build_context(req.user_id, req.question, req.top_k)
            yield sse_frame("sources", {"sources": sources})
            # 知识库为空或完全无命中：确定性拒答，不调用 LLM
            if not context:
                fixed = "知识库暂无相关资料，请先上传文档帮助学习。"
                yield sse_frame("delta", {"content": fixed})
                yield sse_frame("done", {"answer": fixed})
                return
            messages = pipeline.build_messages(req.question, req.history, context)
            answer_parts: list[str] = []
            for delta in llm.stream(messages):
                answer_parts.append(delta)
                yield sse_frame("delta", {"content": delta})
            yield sse_frame("done", {"answer": "".join(answer_parts).strip()})
        except Exception as e:
            yield sse_frame("error", {"message": str(e)})

    return StreamingResponse(gen(), media_type="text/event-stream",
                             headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"})


@router.post("/butler/patrol")
def butler_patrol(req: ButlerPatrolRequest, x_service_token: str | None = Header(default=None)):
    """每日主动巡检：Agent 自主读取数据生成『今日生活提示』"""
    check_service_token(x_service_token)
    answer, trace = butler.run_agent(req.user_id, butler.PATROL_SYSTEM, butler.PATROL_INSTRUCTION, max_turns=8)
    return {"answer": answer, "tool_trace": trace}


@router.post("/butler/weekly")
def butler_weekly(req: ButlerWeeklyRequest, x_service_token: str | None = Header(default=None)):
    """健康周报：主后端汇总事实 → DeepSeek 生成周报文本"""
    check_service_token(x_service_token)
    return {"report": butler.weekly_report(req.facts)}


class ButlerGreetingRequest(BaseModel):
    facts: dict = {}


@router.post("/butler/greeting")
def butler_greeting(req: ButlerGreetingRequest, x_service_token: str | None = Header(default=None)):
    """开场简报问候语：主后端聚合今日事实 facts → DeepSeek 生成 2-3 句中文开场白"""
    check_service_token(x_service_token)
    return {"greeting": butler.greeting(req.facts)}
