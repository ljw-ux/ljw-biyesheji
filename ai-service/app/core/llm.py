"""DeepSeek 大模型客户端（OpenAI 兼容协议）"""
from openai import OpenAI

from app.core.config import DEEPSEEK_API_KEY, DEEPSEEK_BASE_URL, DEEPSEEK_MODEL

_client: OpenAI | None = None


def get_client() -> OpenAI:
    global _client
    if _client is None:
        _client = OpenAI(api_key=DEEPSEEK_API_KEY, base_url=DEEPSEEK_BASE_URL)
    return _client


def chat(messages: list[dict], temperature: float = 0.7) -> str:
    """调用 DeepSeek 对话，返回回答文本"""
    resp = get_client().chat.completions.create(
        model=DEEPSEEK_MODEL,
        messages=messages,
        temperature=temperature,
    )
    return resp.choices[0].message.content or ""


def stream(messages: list[dict], temperature: float = 0.7):
    """流式对话：逐段 yield 回答文本增量（SSE 场景用）"""
    resp = get_client().chat.completions.create(
        model=DEEPSEEK_MODEL,
        messages=messages,
        temperature=temperature,
        stream=True,
    )
    for part in resp:
        if part.choices and part.choices[0].delta and part.choices[0].delta.content:
            yield part.choices[0].delta.content
