"""Nhà cung cấp giả cho test và dev không có khóa API: trả về các phản hồi được nạp sẵn theo thứ tự."""
from __future__ import annotations

import json
from collections import deque
from typing import Any

from app.llm.base import LLMRequest, LLMResult, Usage


class FakeProvider:
    name = "fake"

    def __init__(self, responses: list[Any] | None = None):
        self._responses: deque = deque(responses or [])
        self.requests: list[LLMRequest] = []

    def push(self, response: Any) -> None:
        self._responses.append(response)

    async def generate_json(self, req: LLMRequest) -> LLMResult:
        self.requests.append(req)
        if not self._responses:
            raise AssertionError("FakeProvider: hết phản hồi đã nạp")
        r = self._responses.popleft()
        text = r if isinstance(r, str) else json.dumps(r, ensure_ascii=False)
        return LLMResult(text=text, model="fake", usage=Usage(input_tokens=1000, output_tokens=500))
