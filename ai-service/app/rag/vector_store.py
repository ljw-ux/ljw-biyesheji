"""Chroma 向量库封装：每用户一个 collection"""
import chromadb

from app.core.config import CHROMA_DIR

_client: chromadb.api.ClientAPI | None = None


def get_client() -> chromadb.api.ClientAPI:
    global _client
    if _client is None:
        _client = chromadb.PersistentClient(path=CHROMA_DIR)
    return _client


def get_study_collection(user_id: int):
    """学习助手知识库 collection（每用户隔离）"""
    return get_client().get_or_create_collection(
        name=f"study_{user_id}",
        metadata={"hnsw:space": "cosine"},
    )


def add_chunks(user_id: int, doc_id: int, filename: str, chunks: list[str], vectors: list[list[float]]):
    """文档切片入库"""
    if not chunks:
        return 0
    col = get_study_collection(user_id)
    ids = [f"doc{doc_id}_chunk{i}" for i in range(len(chunks))]
    metadatas = [
        {"user_id": user_id, "doc_id": doc_id, "filename": filename, "chunk_index": i}
        for i in range(len(chunks))
    ]
    col.add(ids=ids, documents=chunks, embeddings=vectors, metadatas=metadatas)
    return len(chunks)


def search(user_id: int, query_vector: list[float], top_k: int = 5):
    """语义检索，返回 [(document, metadata, distance)]"""
    col = get_study_collection(user_id)
    if col.count() == 0:
        return []
    res = col.query(query_embeddings=[query_vector], n_results=min(top_k, col.count()))
    hits = []
    for i in range(len(res["documents"][0])):
        hits.append(
            {
                "document": res["documents"][0][i],
                "metadata": res["metadatas"][0][i],
                "distance": res["distances"][0][i],
            }
        )
    return hits


def delete_doc(user_id: int, doc_id: int):
    col = get_study_collection(user_id)
    col.delete(where={"doc_id": doc_id})
