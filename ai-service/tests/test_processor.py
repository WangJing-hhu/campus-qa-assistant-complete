import pytest
from pathlib import Path
import numpy as np
from ai_service.processor import processor, _is_allowed_callback_url, _validate_path
from ai_service.vector_store import vector_store
from ai_service.embedding import embedding_service

FIXTURES = Path(__file__).parent / "fixtures"

# 将测试 fixtures 目录注入处理器的允许目录列表
processor.extra_allowed_dirs.append(FIXTURES.resolve())


@pytest.fixture(autouse=True)
def offline_embeddings(monkeypatch):
    """Keep unit tests deterministic and independent from DashScope/network access."""
    def embed(texts):
        vectors = []
        for index, _ in enumerate(texts):
            vector = np.zeros(embedding_service.dim, dtype=np.float32)
            vector[index % embedding_service.dim] = 1.0
            vectors.append(vector.tolist())
        return vectors

    def embed_query(_text):
        vector = np.zeros(embedding_service.dim, dtype=np.float32)
        vector[0] = 1.0
        return vector.tolist()

    monkeypatch.setattr(embedding_service, "embed", embed)
    monkeypatch.setattr(embedding_service, "embed_query", embed_query)


def test_process_txt():
    doc_id = 90001
    path = str(FIXTURES / "test.txt")
    count = processor.process(doc_id, path, "TXT测试")
    assert count > 0
    assert vector_store.size > 0


def test_process_docx():
    doc_id = 90002
    path = str(FIXTURES / "test.docx")
    count = processor.process(doc_id, path, "DOCX测试")
    assert count > 0


def test_process_pdf():
    doc_id = 90003
    path = str(FIXTURES / "test.pdf")
    count = processor.process(doc_id, path, "PDF测试")
    assert count > 0
    pdf_metadata = [item for item in vector_store.metadata if item["doc_id"] == doc_id]
    assert pdf_metadata
    assert all(item["page_number"] >= 1 for item in pdf_metadata)


def test_search():
    doc_id = 90004
    path = str(FIXTURES / "test.txt")
    processor.process(doc_id, path, "检索测试")
    vec = embedding_service.embed_query("河海大学")
    results = vector_store.search(vec, 3)
    assert len(results) > 0


def test_id_no_reuse():
    if vector_store.metadata:
        before = max(m["vector_id"] for m in vector_store.metadata)
    else:
        before = 0
    vector_store.remove_by_doc_id(90001)
    path = str(FIXTURES / "test.txt")
    processor.process(90001, path, "ID重复测试")
    after = max(m["vector_id"] for m in vector_store.metadata)
    assert after > before


def test_invalid_path():
    with pytest.raises(ValueError):
        _validate_path("C:/Windows/System32/xxx.txt")


def test_delete_idempotent():
    deleted = vector_store.remove_by_doc_id(99999)
    assert deleted >= 0


def test_delete_actually_removed():
    doc_id = 90005
    processor.process(doc_id, str(FIXTURES / "test.txt"), "删除验证")
    vector_store.remove_by_doc_id(doc_id)
    remaining = [m for m in vector_store.metadata if m["doc_id"] == doc_id]
    assert len(remaining) == 0


def test_official_source_metadata_roundtrip():
    doc_id = 90006
    vector_store.remove_by_doc_id(doc_id)
    processor.process(
        doc_id,
        str(FIXTURES / "test.txt"),
        "官网资料",
        file_name="official.md",
        source_metadata={
            "source_url": "https://www.hhu.edu.cn/example",
            "source_site": "河海大学官网",
            "review_status": "APPROVED",
            "validity_status": "VALID",
        },
    )
    metadata = next(item for item in vector_store.metadata if item["doc_id"] == doc_id)
    assert metadata["file_name"] == "official.md"
    assert metadata["source_url"] == "https://www.hhu.edu.cn/example"
    assert metadata["review_status"] == "APPROVED"


def test_callback_url_allowlist():
    assert _is_allowed_callback_url("http://localhost:8081/api/doc/callback")
    assert _is_allowed_callback_url("http://backend:8081/api/doc/callback")
    assert not _is_allowed_callback_url("http://backend:8081/api/doc/other")
    assert not _is_allowed_callback_url("https://evil.example/api/doc/callback")


def test_callback_checks_http_status(monkeypatch):
    checked = {"value": False}

    class Response:
        def raise_for_status(self):
            checked["value"] = True

    monkeypatch.setattr("ai_service.processor.httpx.post", lambda *args, **kwargs: Response())
    processor._callback(
        "http://localhost:8081/api/doc/callback", 90007, "DONE", "COMPLETED"
    )
    assert checked["value"]
