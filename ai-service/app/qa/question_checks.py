"""Kiểm tra chất lượng câu hỏi do AI sinh và chuyển về định dạng QuestionBody của backend.

Nguyên tắc: câu không đạt được GẮN CẢNH BÁO kèm lý do, KHÔNG bị tự động loại bỏ – giáo viên quyết định.
"""
from __future__ import annotations

import re
import unicodedata
from dataclasses import dataclass, field
from typing import Any

from app.qa import math_verify

#: Số từ tối đa của đề theo lớp (gợi ý, chỉnh được).
MAX_STEM_WORDS = {1: 25, 2: 35, 3: 50, 4: 70, 5: 80}

#: Từ cần giáo viên xem lại khi xuất hiện trong đề cho trẻ (cảnh báo, không chặn).
SENSITIVE_WORDS = ["giết", "máu", "súng", "dao găm", "ma túy", "rượu", "bia", "thuốc lá", "cờ bạc", "đánh nhau",
                   "tự tử", "ma quỷ", "bắt cóc", "xác chết"]

BLANK = re.compile(r"\{\{(\w+)}}")


@dataclass
class Warning:
    code: str
    message: str


@dataclass
class CheckedQuestion:
    type: str
    level: str
    skill_code: str
    body: dict[str, Any]
    explanation: str
    warnings: list[Warning] = field(default_factory=list)
    verification: dict[str, Any] | None = None


def normalize_text(s: str) -> str:
    s = unicodedata.normalize("NFC", s).lower()
    return re.sub(r"\s+", " ", re.sub(r"[^\w\s]", " ", s)).strip()


def similarity(a: str, b: str) -> float:
    """Jaccard trên trigram ký tự – đủ để bắt câu gần trùng (đổi vài chữ)."""
    def grams(s: str) -> set[str]:
        s = f"  {normalize_text(s)} "
        return {s[i:i + 3] for i in range(len(s) - 2)}
    ga, gb = grams(a), grams(b)
    return len(ga & gb) / len(ga | gb) if ga and gb else 0.0


def to_backend_body(q: dict[str, Any]) -> dict[str, Any]:
    """Chuyển câu dạng phẳng của LLM sang JSON đa hình QuestionBody (camelCase) của backend."""
    t = q["type"]
    base = {"type": t, "stem": q["stem"], "mediaIds": []}
    opts = [{"id": o["id"], "text": o["text"]} for o in q.get("options", [])]
    if t == "SINGLE_CHOICE":
        ids = q.get("correct_option_ids", [])
        return {**base, "options": opts, "correctOptionId": ids[0] if ids else None}
    if t == "MULTIPLE_CHOICE":
        return {**base, "options": opts, "correctOptionIds": list(q.get("correct_option_ids", []))}
    if t == "TRUE_FALSE":
        return {**base, "statements": [{"id": s["id"], "text": s["text"], "answer": s["answer"]} for s in q["statements"]]}
    if t == "FILL_BLANK":
        return {**base, "blanks": {b["id"]: b["accepted"] for b in q.get("blanks", [])}, "caseSensitive": False}
    if t == "MATCHING":
        return {**base, "left": opts, "right": [{"id": o["id"], "text": o["text"]} for o in q.get("right_options", [])],
                "pairs": {p["left_id"]: p["right_id"] for p in q.get("pairs", [])}}
    if t == "ORDERING":
        return {**base, "items": opts, "correctOrder": list(q.get("correct_order", []))}
    if t == "SHORT_ANSWER":
        return {**base, "sampleAnswer": q.get("sample_answer", ""),
                "rubric": [{"criterion": "Trả lời đúng ý chính", "points": 1, "guidance": q.get("sample_answer", "")}]}
    raise ValueError(f"Loại câu không hỗ trợ: {t}")


def structure_warnings(q: dict[str, Any]) -> list[Warning]:
    w: list[Warning] = []
    t = q["type"]
    opts = q.get("options", [])
    opt_ids = [o["id"] for o in opts]
    correct = q.get("correct_option_ids", [])
    if t in ("SINGLE_CHOICE", "MULTIPLE_CHOICE"):
        if len({normalize_text(o["text"]) for o in opts}) != len(opts):
            w.append(Warning("DUPLICATE_OPTIONS", "Có hai phương án giống nhau"))
        if len(set(opt_ids)) != len(opt_ids):
            w.append(Warning("DUPLICATE_OPTION_IDS", "Mã phương án bị trùng"))
        if any(c not in opt_ids for c in correct):
            w.append(Warning("KEY_NOT_IN_OPTIONS", "Đáp án đúng không nằm trong các phương án"))
    if t == "SINGLE_CHOICE":
        if len(opts) < 3:
            w.append(Warning("TOO_FEW_OPTIONS", "Trắc nghiệm nên có 3–4 phương án"))
        if len(correct) != 1:
            w.append(Warning("SINGLE_KEY", f"Câu một đáp án nhưng có {len(correct)} đáp án được đánh dấu đúng"))
    if t == "MULTIPLE_CHOICE" and len(correct) < 2:
        w.append(Warning("MULTI_KEY", "Câu nhiều đáp án cần ít nhất 2 đáp án đúng"))
    if t == "TRUE_FALSE" and not q.get("statements"):
        w.append(Warning("NO_STATEMENTS", "Thiếu nhận định Đúng/Sai"))
    if t == "FILL_BLANK":
        in_stem = BLANK.findall(q["stem"])
        declared = [b["id"] for b in q.get("blanks", [])]
        if not in_stem or sorted(in_stem) != sorted(declared):
            w.append(Warning("BLANKS_MISMATCH", "Chỗ trống trong đề và đáp án không khớp"))
        if any(not [a for a in b["accepted"] if a.strip()] for b in q.get("blanks", [])):
            w.append(Warning("BLANK_NO_ANSWER", "Có chỗ trống chưa có đáp án"))
    if t == "MATCHING":
        pairs = q.get("pairs", [])
        right_ids = {o["id"] for o in q.get("right_options", [])}
        if sorted(p["left_id"] for p in pairs) != sorted(opt_ids) or any(p["right_id"] not in right_ids for p in pairs):
            w.append(Warning("MATCHING_PAIRS", "Cặp nối không khớp với hai cột"))
        if len({p["right_id"] for p in pairs}) != len(pairs):
            w.append(Warning("MATCHING_PAIRS", "Hai ô cột trái nối cùng một ô cột phải"))
    if t == "ORDERING" and sorted(q.get("correct_order", [])) != sorted(opt_ids):
        w.append(Warning("ORDERING_KEY", "Thứ tự đúng phải chứa mỗi mục đúng một lần"))
    return w


def language_warnings(q: dict[str, Any], grade: int) -> list[Warning]:
    w: list[Warning] = []
    words = len(q["stem"].split())
    limit = MAX_STEM_WORDS.get(grade, 80)
    if words > limit:
        w.append(Warning("STEM_TOO_LONG", f"Đề dài {words} từ, vượt mức gợi ý {limit} từ cho lớp {grade}"))
    text = normalize_text(" ".join([q["stem"], q.get("explanation", "")]
                                   + [o["text"] for o in q.get("options", [])]
                                   + [s["text"] for s in q.get("statements", [])]))
    for word in SENSITIVE_WORDS:
        if re.search(rf"(?<!\w){re.escape(word)}(?!\w)", text):
            w.append(Warning("SENSITIVE_WORD", f"Có từ cần xem lại với học sinh tiểu học: \"{word}\""))
    return w


def _key_text(q: dict[str, Any]) -> str | None:
    t = q["type"]
    if t == "SINGLE_CHOICE" and len(q.get("correct_option_ids", [])) == 1:
        return next((o["text"] for o in q["options"] if o["id"] == q["correct_option_ids"][0]), None)
    if t == "FILL_BLANK" and len(q.get("blanks", [])) == 1 and q["blanks"][0]["accepted"]:
        return q["blanks"][0]["accepted"][0]
    if t == "SHORT_ANSWER":
        return q.get("sample_answer")
    return None


def math_warnings(q: dict[str, Any], grade: int) -> tuple[list[Warning], dict[str, Any] | None]:
    mc = q.get("math_check") or {}
    expr = (mc.get("expression") or "").strip()
    if not expr:
        return [], None
    try:
        trace = math_verify.evaluate(expr)
    except math_verify.UnsafeExpression as e:
        return [Warning("MATH_UNVERIFIABLE", f"Không kiểm tra được bằng máy: {e}")], None
    computed = trace.value
    verification = {"expression": expr, "computed": math_verify.fmt(computed)}
    w = [Warning("MATH_SCOPE", m) for m in math_verify.grade_warnings(trace, grade)]

    claimed = math_verify.parse_number(mc.get("answer"))
    if claimed is not None and claimed != computed:
        w.append(Warning("MATH_ANSWER_MISMATCH",
                         f"AI ghi đáp án {math_verify.fmt(claimed)} nhưng tính lại được {math_verify.fmt(computed)}"))
    key = math_verify.parse_number(_key_text(q))
    if key is not None and key != computed:
        w.append(Warning("MATH_KEY_MISMATCH",
                         f"Đáp án đánh dấu đúng ({math_verify.fmt(key)}) khác kết quả tính lại ({math_verify.fmt(computed)})"))
    if q["type"] == "SINGLE_CHOICE":
        correct = set(q.get("correct_option_ids", []))
        for o in q.get("options", []):
            if o["id"] not in correct and math_verify.parse_number(o["text"]) == computed:
                w.append(Warning("MATH_SECOND_KEY", f"Phương án {o['id']} cũng bằng kết quả đúng"))
    return w, verification


def check_batch(questions: list[dict[str, Any]], *, grade: int, subject_code: str, allowed_skill_codes: set[str],
                existing_stems: list[str] | None = None, dup_threshold: float = 0.75) -> list[CheckedQuestion]:
    out: list[CheckedQuestion] = []
    seen: list[str] = list(existing_stems or [])
    n_existing = len(seen)
    for q in questions:
        warnings = structure_warnings(q) + language_warnings(q, grade)
        if q["skill_code"] not in allowed_skill_codes:
            warnings.append(Warning("SKILL_OUT_OF_SCOPE", f"Mã kỹ năng {q['skill_code']} không thuộc phạm vi đã chọn"))
        verification = None
        if subject_code == "TOAN":
            mw, verification = math_warnings(q, grade)
            warnings += mw
        for i, prev in enumerate(seen):
            if similarity(q["stem"], prev) >= dup_threshold:
                where = "câu đã có trong ngân hàng" if i < n_existing else "một câu khác trong lần gợi ý này"
                warnings.append(Warning("DUPLICATE", f"Gần trùng với {where}: \"{prev[:80]}\""))
                break
        seen.append(q["stem"])
        out.append(CheckedQuestion(type=q["type"], level=q["level"], skill_code=q["skill_code"],
                                   body=to_backend_body(q), explanation=q.get("explanation", ""),
                                   warnings=warnings, verification=verification))
    return out
