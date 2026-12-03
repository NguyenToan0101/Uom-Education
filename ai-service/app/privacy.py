"""Lớp chặn cuối: không để thông tin cá nhân của học sinh/phụ huynh đi tới nhà cung cấp LLM.

Backend có trách nhiệm ẩn danh hóa (không gửi họ tên, mã học sinh…). Ở đây kiểm tra lại các mẫu dễ nhận biết và
TỪ CHỐI cả yêu cầu nếu phát hiện (fail closed) thay vì cố xóa bớt.
"""
from __future__ import annotations

import re
from typing import Any

_PATTERNS = {
    "email": re.compile(r"[\w.+-]+@[\w-]+\.[\w.-]+"),
    "số điện thoại": re.compile(r"(?<!\d)(?:\+?84|0)(?:[\s.-]?\d){9,10}(?!\d)"),
    "số định danh/CCCD": re.compile(r"(?<!\d)\d{12}(?!\d)"),
    "UUID (mã nội bộ)": re.compile(r"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"),
}


class PersonalDataDetected(Exception):
    pass


def scan(value: Any, path: str = "", skip_keys: frozenset[str] = frozenset()) -> list[str]:
    """Trả về danh sách vị trí nghi chứa dữ liệu cá nhân trong cấu trúc JSON."""
    findings: list[str] = []
    if isinstance(value, dict):
        for k, v in value.items():
            if k in skip_keys:
                continue
            findings += scan(v, f"{path}.{k}" if path else k, skip_keys)
    elif isinstance(value, list):
        for i, v in enumerate(value):
            findings += scan(v, f"{path}[{i}]", skip_keys)
    elif isinstance(value, str):
        for label, rx in _PATTERNS.items():
            if rx.search(value):
                findings.append(f"{path}: {label}")
    return findings


def ensure_no_personal_data(payload: dict[str, Any], skip_keys: frozenset[str] = frozenset()) -> None:
    """skip_keys: các trường kỹ thuật không gửi lên LLM (vd school_id dùng để tính ngân sách)."""
    findings = scan(payload, skip_keys=skip_keys)
    if findings:
        raise PersonalDataDetected("; ".join(findings))
