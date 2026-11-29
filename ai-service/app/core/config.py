"""环境配置读取"""
import os

from dotenv import load_dotenv

load_dotenv()

DEEPSEEK_API_KEY = os.getenv("DEEPSEEK_API_KEY", "")
DEEPSEEK_BASE_URL = os.getenv("DEEPSEEK_BASE_URL", "https://api.deepseek.com")
DEEPSEEK_MODEL = os.getenv("DEEPSEEK_MODEL", "deepseek-chat")

SERVICE_TOKEN = os.getenv("SERVICE_TOKEN")
if not SERVICE_TOKEN:
    raise RuntimeError("环境变量 SERVICE_TOKEN 未配置，请复制 .env.example 为 .env 并填写")
BACKEND_URL = os.getenv("BACKEND_URL", "http://localhost:8080")

MODEL_CACHE_DIR = os.getenv("MODEL_CACHE_DIR", "./models")
CHROMA_DIR = os.getenv("CHROMA_DIR", "./chroma_data")

EMBEDDING_MODEL = "BAAI/bge-m3"
EMBEDDING_DIM = 1024
