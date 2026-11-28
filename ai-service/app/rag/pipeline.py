"""RAG 问答链路：检索 → 组装 prompt → DeepSeek 生成 → 答案+引用"""
from app.core import embedding, llm
from app.rag import vector_store

SYSTEM_PROMPT = (
    "你是一个学习助手，请根据下面的参考资料回答用户问题。"
    "如果资料与问题无关或资料为空，就用你自己的知识回答，但要在回答末尾说明“未在知识库中找到直接依据”。"
    "回答使用中文，条理清晰。"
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


def rag_chat(user_id: int, question: str, top_k: int = 5) -> dict:
    context, sources = build_context(user_id, question, top_k)
    user_content = question if not context else f"参考资料：\n{context}\n\n用户问题：{question}"
    answer = llm.chat(
        [
            {"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": user_content},
        ]
    )
    return {"answer": answer, "sources": sources}
