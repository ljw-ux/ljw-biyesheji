"""RAG 问答链路：检索 → 组装 prompt → DeepSeek 生成 → 答案+引用"""
from app.core import embedding, llm
from app.rag import vector_store

SYSTEM_PROMPT = (
    "你是一个学习助手，请根据下面的参考资料回答用户问题。"
    "如果资料为空或资料与问题完全无关，不要回答问题本身，只回复一句话：知识库暂无相关资料，请先上传文档帮助学习。"
    "仅当资料与问题相关时才依据资料回答，回答使用中文，条理清晰。"
)


def build_context(user_id: int, question: str, top_k: int = 5):
    """检索知识库，返回 (context_text, sources)"""
    query_vec = embedding.embed_query(question)
    hits = vector_store.search(user_id, query_vec, top_k=top_k)
    if not hits:
        return "", []
    parts = []
    sources = []
    for i, hit in enumerate(hits, 1):
        parts.append(f"[{i}] {hit['document']}")
        sources.append(
            {
                "doc_id": hit["metadata"].get("doc_id"),
                "chunk_id": hit["metadata"].get("chunk_index"),
                "filename": hit["metadata"].get("filename"),
                "score": round(1.0 - hit["distance"], 4),
            }
        )
    return "\n\n".join(parts), sources


def build_messages(question: str, history: list[dict] | None, context: str) -> list[dict]:
    """组装 RAG 对话消息：system + 最近 6 条历史 + 附检索资料的问题"""
    user_content = question if not context else f"参考资料：\n{context}\n\n用户问题：{question}"
    messages = [{"role": "system", "content": SYSTEM_PROMPT}]
    # 上下文记忆：只携带最近 6 条（约 3 轮）历史，防止 prompt 过长
    for h in (history or [])[-6:]:
        role = h.get("role")
        content = (h.get("content") or "").strip()
        if role in ("user", "assistant") and content:
            messages.append({"role": role, "content": content[:2000]})
    messages.append({"role": "user", "content": user_content})
    return messages


def rag_chat(user_id: int, question: str, history: list[dict] | None = None, top_k: int = 5) -> dict:
    """带上下文记忆的 RAG 问答：system + 最近历史轮次 + 当前问题（附检索资料）"""
    context, sources = build_context(user_id, question, top_k)
    messages = build_messages(question, history, context)
    answer = llm.chat(messages)
    return {"answer": answer, "sources": sources}
