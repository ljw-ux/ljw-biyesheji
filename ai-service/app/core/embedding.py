"""bge-m3 本地向量化（懒加载单例）"""
import os
import threading

from sentence_transformers import SentenceTransformer

from app.core.config import EMBEDDING_MODEL, MODEL_CACHE_DIR

_lock = threading.Lock()
_model: SentenceTransformer | None = None

# 本地模型目录（ModelScope 下载到 models/bge-m3）
LOCAL_MODEL_DIR = os.path.join(MODEL_CACHE_DIR, "bge-m3")


def get_model() -> SentenceTransformer:
    global _model
    if _model is None:
        with _lock:
            if _model is None:
                if os.path.isdir(LOCAL_MODEL_DIR) and os.path.isfile(
                    os.path.join(LOCAL_MODEL_DIR, "config.json")
                ):
                    # 优先使用本地已下载模型（ModelScope 快照）
                    _model = SentenceTransformer(LOCAL_MODEL_DIR)
                else:
                    # 回退：从 HuggingFace 下载（HF_ENDPOINT 控制镜像源）
                    _model = SentenceTransformer(EMBEDDING_MODEL, cache_folder=MODEL_CACHE_DIR)
    return _model


def embed_texts(texts: list[str]) -> list[list[float]]:
    """批量向量化，返回稠密向量列表"""
    model = get_model()
    vectors = model.encode(texts, normalize_embeddings=True, show_progress_bar=False)
    return [v.tolist() for v in vectors]


def embed_query(text: str) -> list[float]:
    return embed_texts([text])[0]
