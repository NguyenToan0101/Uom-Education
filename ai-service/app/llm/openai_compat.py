"""Nhà cung cấp dùng API tương thích OpenAI (/chat/completions).

Một lớp phủ được các lựa chọn MIỄN PHÍ: Google Gemini (endpoint OpenAI của AI Studio), Groq, OpenRouter (model
":free"), Ollama chạy tại chỗ, hoặc máy chủ tự host (vLLM, LM Studio…). Không cần SDK riêng.
"""
from __future__ import annotations

import json
import logging
import re
from dataclasses import dataclass

import httpx

from app.llm.base import LLMError, LLMRateLimited, LLMRefusal, LLMRequest, LLMResult, LLMTruncated, Usage

log = logging.getLogger(__name__)

_FENCE = re.compile(r"^\s*```(?:json)?\s*(.*?)\s*```\s*$", re.DOTALL)


@dataclass(frozen=True)
class EndpointConfig:
    name: str
    base_url: str
    api_key: str
    model: str
    json_mode: str = "json_object"
    temperature: float = 0.6
    timeout: float = 120.0
    extra_headers: tuple[tuple[str, str], ...] = ()


def schema_instruction(schema: dict) -> str:
    return ("\n\nĐỊNH DẠNG ĐẦU RA BẮT BUỘC: chỉ trả về MỘT đối tượng JSON hợp lệ (không markdown, không giải thích "
            "thêm), tuân thủ đúng JSON Schema sau – đủ mọi trường bắt buộc, không thêm trường lạ:\n"
            + json.dumps(schema, ensure_ascii=False))


def strip_fences(text: str) -> str:
    """Một số model vẫn bọc JSON trong ```json … ``` dù đã dặn – gỡ ra trước khi kiểm tra."""
    m = _FENCE.match(text)
    return m.group(1) if m else text.strip()


class OpenAICompatibleProvider:
    def __init__(self, cfg: EndpointConfig, client: httpx.AsyncClient | None = None):
        self.cfg = cfg
        self.name = cfg.name
        self._client = client or httpx.AsyncClient(timeout=cfg.timeout)
        self._json_mode = cfg.json_mode

    def _body(self, req: LLMRequest, json_mode: str) -> dict:
        body: dict = {
            "model": self.cfg.model,
            "messages": [{"role": "system", "content": req.system + schema_instruction(req.output_schema)},
                         *req.messages],
            "max_tokens": req.max_tokens,
            "temperature": self.cfg.temperature,
        }
        if json_mode == "json_object":
            body["response_format"] = {"type": "json_object"}
        elif json_mode == "json_schema":
            body["response_format"] = {"type": "json_schema",
                                       "json_schema": {"name": "output", "schema": req.output_schema, "strict": True}}
        return body

    async def _post(self, body: dict) -> httpx.Response:
        headers = {"Content-Type": "application/json", **dict(self.cfg.extra_headers)}
        if self.cfg.api_key:
            headers["Authorization"] = f"Bearer {self.cfg.api_key}"
        url = self.cfg.base_url.rstrip("/") + "/chat/completions"
        try:
            return await self._client.post(url, json=body, headers=headers)
        except httpx.TimeoutException as e:
            raise LLMError(f"{self.name}: hết thời gian chờ") from e
        except httpx.HTTPError as e:
            raise LLMError(f"{self.name}: không kết nối được ({type(e).__name__})") from e

    async def generate_json(self, req: LLMRequest) -> LLMResult:
        resp = await self._post(self._body(req, self._json_mode))
        if resp.status_code == 400 and self._json_mode != "none" and "response_format" in resp.text:
            # Model không hỗ trợ chế độ JSON: nhớ lại và chỉ dựa vào lời dặn trong prompt + kiểm tra phía server.
            log.warning("%s/%s không hỗ trợ response_format=%s – tắt", self.name, self.cfg.model, self._json_mode)
            self._json_mode = "none"
            resp = await self._post(self._body(req, "none"))

        if resp.status_code == 429:
            raise LLMRateLimited(f"{self.name}: hết hạn mức miễn phí hoặc gọi quá nhanh")
        if resp.status_code in (401, 403):
            raise LLMError(f"{self.name}: khóa API không hợp lệ hoặc chưa cấu hình")
        if resp.status_code >= 400:
            raise LLMError(f"{self.name}: lỗi {resp.status_code}: {resp.text[:300]}")

        data = resp.json()
        choices = data.get("choices") or []
        if not choices:
            # Gemini trả về rỗng khi bộ lọc an toàn chặn.
            raise LLMRefusal(f"{self.name}: không có kết quả (có thể bị bộ lọc nội dung chặn)")
        choice = choices[0]
        msg = choice.get("message") or {}
        if msg.get("refusal"):
            raise LLMRefusal(f"{self.name}: model từ chối")
        finish = choice.get("finish_reason")
        if finish == "length":
            raise LLMTruncated(f"{self.name}: kết quả bị cắt do vượt max_tokens")
        if finish == "content_filter":
            raise LLMRefusal(f"{self.name}: bị bộ lọc nội dung chặn")
        text = msg.get("content")
        if not text:
            raise LLMError(f"{self.name}: phản hồi rỗng")
        u = data.get("usage") or {}
        return LLMResult(text=strip_fences(text), model=f"{self.name}/{data.get('model') or self.cfg.model}",
                         usage=Usage(input_tokens=u.get("prompt_tokens") or 0,
                                     output_tokens=u.get("completion_tokens") or 0),
                         request_id=data.get("id"))
