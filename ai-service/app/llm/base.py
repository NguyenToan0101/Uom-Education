"""Lớp trừu tượng nhà cung cấp LLM. Đổi nhà cung cấp = thêm một lớp cài LLMProvider, không sửa nghiệp vụ."""
from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any, Protocol


@dataclass(frozen=True)
class LLMRequest:
    system: str
    messages: list[dict[str, Any]]
    #: JSON schema mà kết quả phải tuân theo (đưa vào prompt + response_format nếu nhà cung cấp hỗ trợ)
    output_schema: dict[str, Any]
    #: Hồ sơ tác vụ (generation | grading) – nhà cung cấp có thể chọn model khác nhau theo hồ sơ
    profile: str = "generation"
    max_tokens: int = 8000


@dataclass(frozen=True)
class Usage:
    input_tokens: int = 0
    output_tokens: int = 0


@dataclass(frozen=True)
class LLMResult:
    text: str
    model: str
    usage: Usage = field(default_factory=Usage)
    request_id: str | None = None


class LLMError(Exception):
    """Lỗi từ phía nhà cung cấp (mạng, quá tải, cấu hình…)."""


class LLMRateLimited(LLMError):
    """Hết hạn mức của gói miễn phí / bị giới hạn tần suất – nên chuyển sang nhà cung cấp kế tiếp."""


class LLMRefusal(LLMError):
    """Model từ chối trả lời / bị bộ lọc nội dung chặn."""


class LLMTruncated(LLMError):
    """Kết quả bị cắt do chạm max_tokens."""


class LLMProvider(Protocol):
    name: str

    async def generate_json(self, request: LLMRequest) -> LLMResult:
        """Trả về văn bản JSON tuân theo request.output_schema."""
        ...
