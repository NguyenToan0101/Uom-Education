"""Ghi log token mỗi lần gọi LLM và kiểm tra hạn mức số yêu cầu theo trường/tháng.

Các nhà cung cấp miễn phí giới hạn theo số yêu cầu/ngày, nên hạn mức nội bộ cũng tính theo số lần gọi để một trường
không dùng hết phần chung của cả hệ thống.
"""
from __future__ import annotations

import json
import logging
from dataclasses import asdict, dataclass
from datetime import datetime, timezone

from app.config import Settings
from app.store import KVStore

log = logging.getLogger("uom.ai.usage")

MONTH_TTL = 40 * 24 * 3600


class QuotaExceeded(Exception):
    pass


@dataclass(frozen=True)
class UsageRecord:
    school_id: str
    task: str
    template: str
    model: str
    input_tokens: int
    output_tokens: int
    latency_ms: int
    request_id: str | None
    attempt: int


class UsageTracker:
    def __init__(self, settings: Settings, store: KVStore):
        self._settings = settings
        self._store = store

    @staticmethod
    def month_key(school_id: str) -> str:
        return f"ai:requests:{school_id}:{datetime.now(timezone.utc):%Y-%m}"

    async def used_this_month(self, school_id: str) -> int:
        return int(float(await self._store.get(self.month_key(school_id)) or 0))

    async def ensure_quota(self, school_id: str) -> None:
        """Kiểm tra TRƯỚC khi gọi LLM. Có thể vượt nhẹ do yêu cầu chạy song song – chấp nhận được."""
        if await self.used_this_month(school_id) >= self._settings.monthly_request_quota_per_school:
            raise QuotaExceeded("Trường đã dùng hết lượt AI của tháng này")

    async def record(self, rec: UsageRecord) -> None:
        log.info("llm_usage %s", json.dumps(asdict(rec), ensure_ascii=False))
        await self._store.incr_float(self.month_key(rec.school_id), 1, MONTH_TTL)
