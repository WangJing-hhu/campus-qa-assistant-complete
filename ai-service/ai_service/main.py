from fastapi import FastAPI, HTTPException, Header, Depends
import hmac
from .schemas import (
    ProcessRequest,
    ProcessResponse,
    SearchRequest,
    SearchResponse,
    DeleteResponse,
    HealthResponse,
)
from .processor import processor
from .embedding import embedding_service
from .vector_store import vector_store
from .settings import settings

app = FastAPI(title="AI Service", version="1.0.0")


def verify_internal_token(x_internal_token: str = Header(None)):
    if not x_internal_token or not hmac.compare_digest(x_internal_token, settings.callback_token):
        raise HTTPException(status_code=401, detail="未授权")


@app.post("/process", response_model=ProcessResponse, dependencies=[Depends(verify_internal_token)])
def process(req: ProcessRequest):
    try:
        count = processor.process(
            req.doc_id,
            req.path,
            req.title,
            req.file_name,
            req.callback_url,
            source_metadata={
                "source_url": req.source_url,
                "source_site": req.source_site,
                "source_domain": req.source_domain,
                "category": req.category,
                "published_at": req.published_at,
                "crawled_at": req.crawled_at,
                "source_updated_at": req.source_updated_at,
                "review_status": req.review_status,
                "validity_status": req.validity_status,
            },
        )
        return ProcessResponse(doc_id=req.doc_id, chunk_count=count, status="COMPLETED")
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))


@app.post("/search", response_model=SearchResponse, dependencies=[Depends(verify_internal_token)])
def search(req: SearchRequest):
    vec = embedding_service.embed_query(req.question)
    results = vector_store.search(vec, req.top_k)
    return SearchResponse(
        results=results,
        total=len(results),
    )


@app.delete("/document/{doc_id}", response_model=DeleteResponse, dependencies=[Depends(verify_internal_token)])
def delete_document(doc_id: int):
    count = vector_store.remove_by_doc_id(doc_id)
    return DeleteResponse(doc_id=doc_id, deleted_vectors=count, status="OK")


@app.get("/health", response_model=HealthResponse)
def health():
    return HealthResponse(
        status="OK",
        model=settings.embedding_model,
        index_size=vector_store.size,
    )
