import asyncio
import json

import pytest

from app.generation import GenerationService, InvalidModelOutput
from app.llm.fake_provider import FakeProvider
from app.prompts.registry import load
from app.store import MemoryStore
from app.usage import QuotaExceeded, UsageTracker
from tests.test_questions_api import VALID_OUTPUT, REQUEST


def make(settings, fake):
    store = MemoryStore()
    return GenerationService(fake, settings, store, UsageTracker(settings, store)), store


def variables():
    v = {k: REQUEST[k] for k in REQUEST if k not in ("school_id", "variation", "subject_code")}
    v.setdefault("levels", None), v.setdefault("context_text", None), v.setdefault("avoid_stems", [])
    return v


def test_retries_with_feedback_then_succeeds(settings):
    fake = FakeProvider(["{không phải json", {"questions": [{"type": "SINGLE_CHOICE"}]}, VALID_OUTPUT])
    svc, _ = make(settings, fake)
    out = asyncio.run(svc.run(load("question_suggest"), variables(), school_id="s1", task="t"))
    assert out.attempts == 3
    assert "Lỗi cần sửa" in fake.requests[1].messages[0]["content"]
    assert fake.requests[0].output_schema["required"] == ["questions"]


def test_gives_up_after_max_retries(settings):
    svc, _ = make(settings, FakeProvider(["x", "y", "z"]))
    with pytest.raises(InvalidModelOutput):
        asyncio.run(svc.run(load("question_suggest"), variables(), school_id="s1", task="t"))


def test_cache_hit_skips_provider(settings):
    fake = FakeProvider([VALID_OUTPUT])
    svc, _ = make(settings, fake)
    t = load("question_suggest")
    asyncio.run(svc.run(t, variables(), school_id="s1", task="t"))
    again = asyncio.run(svc.run(t, variables(), school_id="s1", task="t"))
    assert again.cached and len(fake.requests) == 1


def test_quota_enforced_before_calling(settings):
    fake = FakeProvider([VALID_OUTPUT] * 10)
    svc, store = make(settings, fake)
    asyncio.run(store.incr_float(UsageTracker.month_key("s1"), 5, 100))   # đã gọi 5 lần = hạn mức 5
    with pytest.raises(QuotaExceeded):
        asyncio.run(svc.run(load("question_suggest"), variables(), school_id="s1", task="t", cache_salt="new"))
    assert fake.requests == []


def test_template_renders_skills_and_hides_school_id(settings):
    fake = FakeProvider([VALID_OUTPUT])
    svc, _ = make(settings, fake)
    asyncio.run(svc.run(load("question_suggest"), variables(), school_id="truong-bi-mat", task="t"))
    prompt = fake.requests[0].messages[0]["content"]
    assert "TOAN.2.PT.03" in prompt and "truong-bi-mat" not in prompt
    assert json.loads(json.dumps(fake.requests[0].output_schema))  # schema serialisable
