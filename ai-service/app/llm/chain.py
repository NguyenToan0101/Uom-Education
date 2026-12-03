"""Chuỗi dự phòng: thử lần lượt các nhà cung cấp miễn phí. Nhà cung cấp vừa báo hết hạn mức bị tạm bỏ qua."""
from __future__ import annotations

import logging
import time

from app.llm.base import LLMError, LLMProvider, LLMRateLimited, LLMRequest, LLMResult, LLMTruncated

log = logging.getLogger(__name__)


class ChainProvider:
    def __init__(self, providers: list[LLMProvider], cooldown_seconds: float = 60.0, clock=time.monotonic):
        if not providers:
            raise ValueError("Cần ít nhất một nhà cung cấp LLM")
        self._providers = providers
        self._cooldown = cooldown_seconds
        self._clock = clock
        self._blocked_until: dict[str, float] = {}
        self.name = ",".join(p.name for p in providers)

    async def generate_json(self, req: LLMRequest) -> LLMResult:
        now = self._clock()
        ready = [p for p in self._providers if self._blocked_until.get(p.name, 0) <= now]
        # Tất cả đang bị chặn tạm thời: vẫn thử theo thứ tự thay vì từ chối ngay.
        candidates = ready or self._providers
        errors: list[str] = []
        for p in candidates:
            try:
                return await p.generate_json(req)
            except LLMTruncated:
                raise  # đổi nhà cung cấp không giúp được – để tầng trên xử lý
            except LLMRateLimited as e:
                self._blocked_until[p.name] = self._clock() + self._cooldown
                errors.append(str(e))
            except LLMError as e:
                errors.append(str(e))
            log.warning("LLM %s lỗi, chuyển nhà cung cấp kế tiếp: %s", p.name, errors[-1])
        if errors and all("hết hạn mức" in e for e in errors):
            raise LLMRateLimited("; ".join(errors))
        raise LLMError("; ".join(errors))
