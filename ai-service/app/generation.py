"""Pipeline gọi LLM có cấu trúc: render prompt → chặn dữ liệu cá nhân → cache → hạn mức → gọi → validate → retry."""
from __future__ import annotations

import hashlib
import json
import logging
import time
from dataclasses import dataclass
from typing import Any, Callable

import jsonschema

from app.config import Settings
from app.llm.base import LLMProvider, LLMRequest
from app.privacy import ensure_no_personal_data
from app.prompts.registry import PromptTemplate
from app.store import KVStore
from app.usage import UsageRecord, UsageTracker

log = logging.getLogger(__name__)


class InvalidModelOutput(Exception):
    """Model trả về JSON sai định dạng sau khi đã thử lại."""


@dataclass(frozen=True)
class GenerationOutcome:
    data: dict[str, Any]
    template_ref: str
    model: str
    cached: bool
    attempts: int


#: Kiểm tra thêm sau JSON schema; trả về lỗi ĐỊNH DẠNG (sẽ yêu cầu model sửa). Lỗi chất lượng không đưa vào đây.
FormatValidator = Callable[[dict[str, Any]], list[str]]


class GenerationService:
    def __init__(self, provider: LLMProvider, settings: Settings, store: KVStore, usage: UsageTracker):
        self._provider = provider
        self._settings = settings
        self._store = store
        self._usage = usage

    async def run(self, template: PromptTemplate, variables: dict[str, Any], *, school_id: str, task: str,
                  validate: FormatValidator | None = None, cache_salt: str = "") -> GenerationOutcome:
        system = template.render_system()
        user = template.render_user(**variables)
        # Kiểm tra đúng văn bản sẽ gửi đi, không phải request thô.
        ensure_no_personal_data({"system": system, "user": user})

        cache_key = "ai:cache:" + hashlib.sha256(json.dumps(
            [template.ref, self._provider.name, system, user, cache_salt], ensure_ascii=False).encode()).hexdigest()
        if (hit := await self._store.get(cache_key)) is not None:
            cached = json.loads(hit)
            return GenerationOutcome(cached["data"], template.ref, cached["model"], cached=True, attempts=0)

        await self._usage.ensure_quota(school_id)

        prompt = user
        last_errors: list[str] = []
        for attempt in range(1, self._settings.max_format_retries + 2):
            started = time.monotonic()
            result = await self._provider.generate_json(LLMRequest(
                system=system, messages=[{"role": "user", "content": prompt}], output_schema=template.output_schema,
                profile=template.model_profile, max_tokens=template.max_tokens))
            await self._usage.record(UsageRecord(
                school_id=school_id, task=task, template=template.ref, model=result.model,
                input_tokens=result.usage.input_tokens, output_tokens=result.usage.output_tokens,
                latency_ms=int((time.monotonic() - started) * 1000), request_id=result.request_id, attempt=attempt))

            last_errors = _validate(result.text, template.output_schema, validate)
            if not last_errors:
                data = json.loads(result.text)
                await self._store.set(cache_key, json.dumps({"data": data, "model": result.model}, ensure_ascii=False),
                                      self._settings.cache_ttl_seconds)
                return GenerationOutcome(data, template.ref, result.model, cached=False, attempts=attempt)

            log.warning("Định dạng sai (%s, lần %d): %s", template.ref, attempt, last_errors[:5])
            # Gửi lại yêu cầu mới kèm bản lỗi và danh sách lỗi (không phát lại lượt assistant cũ).
            prompt = (f"{user}\n\n---\nLần trước bạn trả về JSON chưa hợp lệ:\n\"\"\"\n{result.text[:20000]}\n\"\"\"\n"
                      "Lỗi cần sửa:\n" + "\n".join(f"- {e}" for e in last_errors[:20]) +
                      "\nHãy trả lại TOÀN BỘ kết quả đã sửa.")
        raise InvalidModelOutput("; ".join(last_errors[:5]))


def _validate(text: str, schema: dict[str, Any], extra: FormatValidator | None) -> list[str]:
    try:
        data = json.loads(text)
    except json.JSONDecodeError as e:
        return [f"Không phải JSON hợp lệ: {e.msg} (vị trí {e.pos})"]
    errors = [f"{'/'.join(map(str, err.path)) or '(gốc)'}: {err.message}"
              for err in jsonschema.Draft202012Validator(schema).iter_errors(data)]
    if not errors and extra:
        errors = extra(data)
    return errors
