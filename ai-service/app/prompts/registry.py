"""Prompt template có version, lưu dạng YAML: app/prompts/templates/<id>/v<N>.yaml.

Không viết prompt cứng trong code. Mỗi kết quả AI ghi lại "<id>@v<N>" để truy vết; đổi prompt = thêm file
phiên bản mới (giữ bản cũ để so sánh / quay lại), rồi đổi ACTIVE_VERSIONS.
"""
from __future__ import annotations

from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path
from typing import Any

import yaml
from jinja2 import Environment, StrictUndefined

TEMPLATES_DIR = Path(__file__).parent / "templates"

#: Phiên bản đang dùng của từng template.
ACTIVE_VERSIONS: dict[str, int] = {
    "question_suggest": 1,
    "essay_grading": 1,
}

_jinja = Environment(undefined=StrictUndefined, autoescape=False, trim_blocks=True, lstrip_blocks=True)


@dataclass(frozen=True)
class PromptTemplate:
    id: str
    version: int
    model_profile: str
    max_tokens: int
    system: str
    user: str
    output_schema: dict[str, Any]

    @property
    def ref(self) -> str:
        return f"{self.id}@v{self.version}"

    def render_user(self, **variables: Any) -> str:
        return _jinja.from_string(self.user).render(**variables)

    def render_system(self) -> str:
        # System prompt cố định (không có biến): cho phép viết ký hiệu như {{b1}} mà không bị Jinja hiểu nhầm.
        return self.system


@lru_cache
def load(template_id: str, version: int | None = None) -> PromptTemplate:
    v = version if version is not None else ACTIVE_VERSIONS[template_id]
    path = TEMPLATES_DIR / template_id / f"v{v}.yaml"
    data = yaml.safe_load(path.read_text(encoding="utf-8"))
    if data.get("id") != template_id or data.get("version") != v:
        raise ValueError(f"{path}: id/version trong file không khớp tên file")
    return PromptTemplate(
        id=template_id,
        version=v,
        model_profile=data.get("model_profile", "generation"),
        max_tokens=int(data.get("max_tokens", 8000)),
        system=data["system"],
        user=data["user"],
        output_schema=data["output_schema"],
    )
