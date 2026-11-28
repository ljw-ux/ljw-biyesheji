"""文本解析与切分"""
from langchain_text_splitters import RecursiveCharacterTextSplitter

CHUNK_SIZE = 500
CHUNK_OVERLAP = 100


def split_text(text: str) -> list[str]:
    """长文本切分为语义片段"""
    splitter = RecursiveCharacterTextSplitter(
        chunk_size=CHUNK_SIZE,
        chunk_overlap=CHUNK_OVERLAP,
        separators=["\n\n", "\n", "。", "！", "？", "，", " ", ""],
    )
    chunks = [c.strip() for c in splitter.split_text(text) if c.strip()]
    return chunks


def parse_file(filename: str, data: bytes) -> str:
    """按文件类型解析为纯文本（txt/md/pdf/docx）"""
    lower = filename.lower()
    if lower.endswith(".pdf"):
        import io

        from pypdf import PdfReader

        reader = PdfReader(io.BytesIO(data))
        return "\n".join(page.extract_text() or "" for page in reader.pages)
    if lower.endswith(".docx"):
        import io

        import docx as pydocx

        doc = pydocx.Document(io.BytesIO(data))
        return "\n".join(p.text for p in doc.paragraphs)
    # 默认按文本处理（txt / md）
    return data.decode("utf-8", errors="ignore")
