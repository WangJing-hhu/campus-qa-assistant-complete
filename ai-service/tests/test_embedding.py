from types import SimpleNamespace

import numpy as np

from ai_service.embedding import EmbeddingService


def test_embed_splits_dashscope_batches_at_ten(monkeypatch):
    calls: list[list[str]] = []

    def fake_call(**kwargs):
        batch = kwargs["input"]
        calls.append(batch)
        assert len(batch) <= 10
        return SimpleNamespace(
            status_code=200,
            output={
                "embeddings": [
                    {"embedding": [3.0, 4.0]}
                    for _ in batch
                ]
            },
        )

    monkeypatch.setattr("ai_service.embedding.TextEmbedding.call", fake_call)
    service = EmbeddingService()
    vectors = service.embed([f"chunk-{index}" for index in range(23)])

    assert [len(batch) for batch in calls] == [10, 10, 3]
    assert len(vectors) == 23
    assert np.allclose(vectors[0], [0.6, 0.8])


def test_embed_rejects_incomplete_dashscope_response(monkeypatch):
    monkeypatch.setattr(
        "ai_service.embedding.TextEmbedding.call",
        lambda **kwargs: SimpleNamespace(
            status_code=200,
            output={"embeddings": []},
        ),
    )

    service = EmbeddingService()

    try:
        service.embed(["missing-vector"])
    except RuntimeError as exc:
        assert "返回数量异常" in str(exc)
    else:
        raise AssertionError("Embedding 数量不一致时必须失败")
