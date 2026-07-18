from pydantic import BaseModel
from typing import Optional


class ProcessRequest(BaseModel):
    doc_id: int
    path: str
    title: str
    file_name: str
    callback_url: Optional[str] = None
    source_url: Optional[str] = None
    source_site: Optional[str] = None
    source_domain: Optional[str] = None
    category: Optional[str] = None
    published_at: Optional[str] = None
    crawled_at: Optional[str] = None
    source_updated_at: Optional[str] = None
    review_status: Optional[str] = None
    validity_status: Optional[str] = None


class ProcessResponse(BaseModel):
    doc_id: int
    chunk_count: int
    status: str


class SearchRequest(BaseModel):
    question: str
    top_k: int = 5


class SearchResult(BaseModel):
    content: str
    doc_id: int
    chunk_idx: int
    page_number: Optional[int] = None
    title: str
    file_name: str
    score: float
    source_url: Optional[str] = None
    source_site: Optional[str] = None
    source_domain: Optional[str] = None
    category: Optional[str] = None
    published_at: Optional[str] = None
    crawled_at: Optional[str] = None
    source_updated_at: Optional[str] = None
    review_status: Optional[str] = None
    validity_status: Optional[str] = None


class SearchResponse(BaseModel):
    results: list[SearchResult]
    total: int


class DeleteResponse(BaseModel):
    doc_id: int
    deleted_vectors: int
    status: str


class HealthResponse(BaseModel):
    status: str
    model: str
    index_size: int


class CallbackRequest(BaseModel):
    doc_id: int
    stage: str
    status: str
    error_message: Optional[str] = None
    chunk_count: Optional[int] = None
