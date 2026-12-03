import pytest
from fastapi.testclient import TestClient

from app.config import Settings
from app.llm.fake_provider import FakeProvider
from app.reading.asr import FakeASR
from app.main import create_app
from app.store import MemoryStore


@pytest.fixture
def fake() -> FakeProvider:
    return FakeProvider()


@pytest.fixture
def settings() -> Settings:
    return Settings(_env_file=None, llm_provider="fake", service_token="secret", monthly_request_quota_per_school=5)


@pytest.fixture
def asr() -> FakeASR:
    return FakeASR()


@pytest.fixture
def client(fake, settings, asr) -> TestClient:
    return TestClient(create_app(settings=settings, provider=fake, store=MemoryStore(), asr=asr))
