import json
import numpy as np
import faiss
import threading
from pathlib import Path
from .settings import settings

class VectorStore:
    def __init__(self):
        self.data_dir = Path(settings.data_dir)
        self.data_dir.mkdir(parents=True, exist_ok=True)
        self.index_path = self.data_dir / "faiss.index"
        self.meta_path = self.data_dir / "metadata.json"
        self.dim = settings.embedding_dim
        self.lock = threading.Lock()
        self.index: faiss.IndexIDMap2 | None = None
        self.metadata: list[dict] = []
        self._metadata_by_id: dict[int, dict] = {}
        self._next_id = 0
        self._load()

    def _load(self):
        if self.index_path.exists():
            self.index = faiss.read_index(str(self.index_path))
            if self.index.d != self.dim:
                raise RuntimeError(
                    f"FAISS 索引维度 {self.index.d} 与配置维度 {self.dim} 不一致，请重建索引"
                )
        else:
            base = faiss.IndexFlatIP(self.dim)
            self.index = faiss.IndexIDMap2(base)
        if self.meta_path.exists():
            self.metadata = json.loads(self.meta_path.read_text(encoding="utf-8"))
            if self.metadata:
                self._next_id = max(m["vector_id"] for m in self.metadata) + 1
        self._metadata_by_id = {
            int(meta["vector_id"]): meta for meta in self.metadata
        }

    def _save(self):
        faiss.write_index(self.index, str(self.index_path))
        self.meta_path.write_text(
            json.dumps(self.metadata, ensure_ascii=False), encoding="utf-8"
        )

    def add(self, vectors: list[list[float]], metas: list[dict]) -> int:
        with self.lock:
            ids = list(range(self._next_id, self._next_id + len(vectors)))
            self._next_id += len(vectors)
            mat = np.array(vectors, dtype=np.float32)
            if mat.ndim != 2 or mat.shape[1] != self.dim:
                raise ValueError(
                    f"Embedding 维度错误，期望 {self.dim}，实际 {mat.shape if mat.ndim else 'scalar'}"
                )
            self.index.add_with_ids(mat, np.array(ids, dtype=np.int64))
            for i, meta in enumerate(metas):
                meta["vector_id"] = ids[i]
                self.metadata.append(meta)
                self._metadata_by_id[ids[i]] = meta
            self._save()
            return len(vectors)

    def search(self, query_vec: list[float], top_k: int) -> list[dict]:
        with self.lock:
            if self.index.ntotal == 0:
                return []
            mat = np.array([query_vec], dtype=np.float32)
            scores, ids = self.index.search(mat, min(top_k, self.index.ntotal))
            results = []
            for score, vid in zip(scores[0], ids[0]):
                if vid < 0:
                    continue
                meta = self._metadata_by_id.get(int(vid))
                if meta is not None:
                    results.append({**meta, "score": float(score)})
            return results

    def remove_by_doc_id(self, doc_id: int) -> int:
        with self.lock:
            ids_to_remove = [
                m["vector_id"]
                for m in self.metadata
                if m.get("doc_id") == doc_id
            ]
            if ids_to_remove:
                self.index.remove_ids(np.array(ids_to_remove, dtype=np.int64))
                self.metadata = [
                    m for m in self.metadata if m.get("doc_id") != doc_id
                ]
                for vector_id in ids_to_remove:
                    self._metadata_by_id.pop(int(vector_id), None)
                self._save()
            return len(ids_to_remove)

    @property
    def size(self) -> int:
        return self.index.ntotal if self.index else 0

vector_store = VectorStore()
