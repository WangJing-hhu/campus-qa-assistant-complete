import numpy as np
from dashscope import TextEmbedding
from .settings import settings

class EmbeddingService:
    MAX_BATCH_SIZE = 10

    def __init__(self):
        self.model = settings.embedding_model
        self.dim = settings.embedding_dim

    def embed(self, texts: list[str]) -> list[list[float]]:
        if not texts:
            return []
        embeddings = []
        for start in range(0, len(texts), self.MAX_BATCH_SIZE):
            batch = texts[start:start + self.MAX_BATCH_SIZE]
            resp = TextEmbedding.call(
                model=self.model,
                input=batch,
                api_key=settings.dashscope_api_key,
                text_type="document",
            )
            if resp.status_code != 200:
                raise RuntimeError(f"Embedding失败: {resp.message}")
            batch_embeddings = resp.output.get("embeddings", [])
            if len(batch_embeddings) != len(batch):
                raise RuntimeError(
                    f"Embedding返回数量异常: 请求 {len(batch)} 条，返回 {len(batch_embeddings)} 条"
                )
            for emb in batch_embeddings:
                vec = np.array(emb["embedding"], dtype=np.float32)
                norm = np.linalg.norm(vec)
                if norm > 0:
                    vec = vec / norm
                embeddings.append(vec.tolist())
        return embeddings

    def embed_query(self, text: str) -> list[float]:
        resp = TextEmbedding.call(
            model=self.model,
            input=[text],
            api_key=settings.dashscope_api_key,
            text_type="query",
        )
        if resp.status_code != 200:
            raise RuntimeError(f"Embedding失败: {resp.message}")
        vec = np.array(resp.output["embeddings"][0]["embedding"], dtype=np.float32)
        norm = np.linalg.norm(vec)
        if norm > 0:
            vec = vec / norm
        return vec.tolist()

embedding_service = EmbeddingService()
