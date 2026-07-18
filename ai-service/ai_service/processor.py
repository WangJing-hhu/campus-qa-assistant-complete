import httpx
import logging
from pathlib import Path
from urllib.parse import urlparse
from langchain_text_splitters import RecursiveCharacterTextSplitter
from .file_reader import file_reader
from .embedding import embedding_service
from .vector_store import vector_store
from .settings import settings

log = logging.getLogger(__name__)


def _is_allowed_callback_url(url: str) -> bool:
    parsed = urlparse(url)
    return (
        parsed.scheme in {"http", "https"}
        and (parsed.hostname or "").lower() in settings.callback_allowed_hosts
        and parsed.path == "/api/doc/callback"
        and not parsed.username
        and not parsed.password
    )


def _validate_path(path: str, extra_allowed_dirs: list[Path] | None = None):
    """使用 Path.resolve() 和 is_relative_to() 严格校验路径，防止目录遍历攻击。"""
    target = Path(path).resolve()

    # 始终允许配置的上传目录
    roots = [Path(settings.upload_dir).resolve()]

    # 合并额外允许的目录（测试 fixtures 等由测试代码注入）
    if extra_allowed_dirs:
        roots.extend(extra_allowed_dirs)

    for root in roots:
        if target.is_relative_to(root):
            return

    raise ValueError(f"不允许的文件路径: {path}")


class DocumentProcessor:
    def __init__(self):
        self.splitter = RecursiveCharacterTextSplitter(
            chunk_size=settings.chunk_size,
            chunk_overlap=settings.chunk_overlap,
            separators=["\n\n", "\n", "。", "！", "？", "；", "，", " ", ""],
        )
        # 额外允许的目录，测试代码可注入 fixtures 目录
        self.extra_allowed_dirs: list[Path] = []

    def process(
        self,
        doc_id: int,
        path: str,
        title: str,
        file_name: str | None = None,
        callback_url: str | None = None,
        source_metadata: dict | None = None,
    ):
        _validate_path(path, self.extra_allowed_dirs)
        vector_store.remove_by_doc_id(doc_id)

        self._callback(callback_url, doc_id, "EXTRACTING", "PROCESSING")

        try:
            sections = file_reader.extract_sections(path)
        except Exception as e:
            self._callback(callback_url, doc_id, "EXTRACTING", "FAILED", str(e))
            raise

        if not sections or sum(len(section.text.strip()) for section in sections) < 10:
            self._callback(callback_url, doc_id, "EXTRACTING", "FAILED", "文本内容为空")
            raise ValueError("文本内容为空")

        self._callback(callback_url, doc_id, "SPLITTING", "PROCESSING")

        chunk_entries: list[tuple[str, int | None]] = []
        for section in sections:
            chunk_entries.extend(
                (chunk, section.page_number)
                for chunk in self.splitter.split_text(section.text)
                if chunk.strip()
            )
        if not chunk_entries:
            self._callback(callback_url, doc_id, "SPLITTING", "FAILED", "切分结果为空")
            raise ValueError("切分结果为空")

        self._callback(callback_url, doc_id, "EMBEDDING", "PROCESSING")

        batch_size = embedding_service.MAX_BATCH_SIZE
        all_vectors = []
        chunks = [entry[0] for entry in chunk_entries]
        for i in range(0, len(chunks), batch_size):
            batch = chunks[i:i + batch_size]
            vecs = embedding_service.embed(batch)
            all_vectors.extend(vecs)

        self._callback(callback_url, doc_id, "INDEXING", "PROCESSING")

        file_name = file_name or Path(path).name
        source_metadata = {
            key: value for key, value in (source_metadata or {}).items() if value is not None
        }
        metas = []
        for i, (chunk, page_number) in enumerate(chunk_entries):
            meta = {
                "doc_id": doc_id,
                "chunk_idx": i,
                "content": chunk,
                "title": title,
                "file_name": file_name,
                "page_number": page_number,
                **source_metadata,
            }
            metas.append(meta)
        vector_store.add(all_vectors, metas)

        self._callback(callback_url, doc_id, "DONE", "COMPLETED", chunk_count=len(chunks))
        return len(chunks)

    def _callback(self, url: str | None, doc_id: int, stage: str, status: str,
                  error: str = None, chunk_count: int = None):
        if url and not _is_allowed_callback_url(url):
            log.warning("拒绝不在白名单中的回调地址: %s", url)
            return
        if not url:
            return
        try:
            payload = {"doc_id": doc_id, "stage": stage, "status": status}
            if error:
                payload["error_message"] = error
            if chunk_count is not None:
                payload["chunk_count"] = chunk_count
            response = httpx.post(
                url,
                json=payload,
                timeout=10,
                headers={"Authorization": f"Bearer {settings.callback_token}"},
            )
            response.raise_for_status()
        except Exception as exc:
            log.warning(
                "文档状态回调失败: url=%s doc_id=%s stage=%s status=%s error=%s",
                url,
                doc_id,
                stage,
                status,
                exc,
            )

processor = DocumentProcessor()
