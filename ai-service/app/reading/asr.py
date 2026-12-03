"""Nhận dạng giọng nói (ASR) cho Luyện đọc. Lớp trừu tượng giống LLM: đổi nhà cung cấp không sửa nghiệp vụ.

- groq: Whisper large v3 trên gói miễn phí của Groq (gửi âm thanh ra ngoài – chỉ dùng khi phụ huynh đã đồng ý).
- custom: máy chủ tự host tương thích OpenAI /audio/transcriptions (faster-whisper-server / speaches…) – khuyến nghị
  cho môi trường thật vì giọng đọc của trẻ không rời hạ tầng của trường.
- fake: trả về văn bản cố định / do test nạp sẵn.
"""
from __future__ import annotations

from collections import deque
from typing import Protocol

import httpx

from app.config import Settings
from app.llm.base import LLMError, LLMRateLimited


class ASRProvider(Protocol):
    name: str

    async def transcribe(self, audio: bytes, filename: str, content_type: str, language: str = "vi") -> str: ...


class FakeASR:
    name = "fake"

    def __init__(self, transcripts: list[str] | None = None):
        self._queue: deque[str] = deque(transcripts or [])
        self.calls = 0

    def push(self, transcript: str) -> None:
        self._queue.append(transcript)

    async def transcribe(self, audio: bytes, filename: str, content_type: str, language: str = "vi") -> str:
        self.calls += 1
        return self._queue.popleft() if self._queue else ""


class OpenAICompatibleASR:
    def __init__(self, name: str, base_url: str, api_key: str, model: str, timeout: float = 120.0):
        self.name = name
        self._url = base_url.rstrip("/") + "/audio/transcriptions"
        self._key = api_key
        self._model = model
        self._client = httpx.AsyncClient(timeout=timeout)

    async def transcribe(self, audio: bytes, filename: str, content_type: str, language: str = "vi") -> str:
        # KHÔNG gửi văn bản bài đọc làm "prompt": sẽ khiến ASR "đoán" theo bài và che mất lỗi đọc của trẻ.
        headers = {"Authorization": f"Bearer {self._key}"} if self._key else {}
        try:
            resp = await self._client.post(self._url, headers=headers,
                                           data={"model": self._model, "language": language, "response_format": "json",
                                                 "temperature": "0"},
                                           files={"file": (filename, audio, content_type)})
        except httpx.HTTPError as e:
            raise LLMError(f"ASR {self.name}: không kết nối được") from e
        if resp.status_code == 429:
            raise LLMRateLimited(f"ASR {self.name}: hết hạn mức miễn phí")
        if resp.status_code >= 400:
            raise LLMError(f"ASR {self.name}: lỗi {resp.status_code}: {resp.text[:200]}")
        return (resp.json().get("text") or "").strip()


def create_asr(s: Settings) -> ASRProvider:
    if s.asr_provider == "fake":
        return FakeASR()
    if s.asr_provider == "groq":
        return OpenAICompatibleASR("groq", s.asr_base_url or "https://api.groq.com/openai/v1",
                                   s.asr_api_key or s.groq_api_key, s.asr_model)
    if s.asr_provider == "custom":
        if not s.asr_base_url:
            raise ValueError("ASR custom cần ASR_BASE_URL")
        return OpenAICompatibleASR("custom", s.asr_base_url, s.asr_api_key, s.asr_model)
    raise ValueError(f"ASR_PROVIDER không hỗ trợ: {s.asr_provider}")
