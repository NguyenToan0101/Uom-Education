"""Chấm bài đọc thành tiếng: so khớp từng tiếng (âm tiết) của bài đọc với văn bản nhận dạng được.

Tiếng Việt viết tách theo âm tiết nên đơn vị so khớp là "tiếng". Phân loại từng tiếng của bài:
- CORRECT: đọc đúng.
- TONE:    đọc đúng âm nhưng sai dấu thanh / dấu phụ (vd "mẹ" → "me") – lỗi phổ biến ở lớp 1–2, tách riêng để GV luyện.
- WRONG:   đọc thành tiếng khác.
- MISSED:  bỏ sót.
Tiếng đọc thừa (không có trong bài) được đếm riêng (insertions).
"""
from __future__ import annotations

import re
import unicodedata
from dataclasses import dataclass, field

_WORD = re.compile(r"[\wÀ-ỹ]+", re.UNICODE)


def tokens(text: str) -> list[str]:
    """Tách văn bản thành các tiếng, giữ nguyên dạng hiển thị (để tô màu trên giao diện)."""
    return _WORD.findall(unicodedata.normalize("NFC", text))


def norm(word: str) -> str:
    return unicodedata.normalize("NFC", word).lower()


def strip_marks(word: str) -> str:
    """Bỏ dấu thanh và dấu phụ: "mẹ" → "me", "đường" → "duong"."""
    s = unicodedata.normalize("NFD", norm(word)).replace("đ", "d")
    return "".join(c for c in s if unicodedata.category(c) != "Mn")


@dataclass
class WordResult:
    text: str
    status: str
    heard: str | None = None


@dataclass
class Assessment:
    words: list[WordResult]
    transcript: str
    correct: int
    tone_errors: int
    wrong: int
    missed: int
    insertions: int
    accuracy: float           # (đúng + 0.5 × sai dấu) / tổng số tiếng của bài, 0..1
    words_per_minute: float | None
    stars: int                # 0..3 để hiển thị cho học sinh
    tips: list[str] = field(default_factory=list)


def _align(ref: list[str], hyp: list[str]) -> list[tuple[int | None, int | None]]:
    """Căn chỉnh Levenshtein mức tiếng; chi phí thay thế thấp hơn nếu chỉ khác dấu."""
    n, m = len(ref), len(hyp)
    rn, hn = [norm(w) for w in ref], [norm(w) for w in hyp]
    rs, hs = [strip_marks(w) for w in ref], [strip_marks(w) for w in hyp]

    def sub_cost(i: int, j: int) -> float:
        if rn[i] == hn[j]:
            return 0
        return 0.5 if rs[i] == hs[j] else 1.0

    d = [[0.0] * (m + 1) for _ in range(n + 1)]
    for i in range(1, n + 1):
        d[i][0] = i
    for j in range(1, m + 1):
        d[0][j] = j
    for i in range(1, n + 1):
        for j in range(1, m + 1):
            d[i][j] = min(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + sub_cost(i - 1, j - 1))
    pairs: list[tuple[int | None, int | None]] = []
    i, j = n, m
    while i > 0 or j > 0:
        if i > 0 and j > 0 and d[i][j] == d[i - 1][j - 1] + sub_cost(i - 1, j - 1):
            pairs.append((i - 1, j - 1)); i -= 1; j -= 1
        elif i > 0 and d[i][j] == d[i - 1][j] + 1:
            pairs.append((i - 1, None)); i -= 1
        else:
            pairs.append((None, j - 1)); j -= 1
    return pairs[::-1]


def assess(reference_text: str, transcript: str, duration_ms: int | None) -> Assessment:
    ref, hyp = tokens(reference_text), tokens(transcript)
    words: list[WordResult] = []
    insertions = 0
    for ri, hi in _align(ref, hyp):
        if ri is None:
            insertions += 1
            continue
        if hi is None:
            words.append(WordResult(ref[ri], "MISSED"))
        elif norm(ref[ri]) == norm(hyp[hi]):
            words.append(WordResult(ref[ri], "CORRECT"))
        elif strip_marks(ref[ri]) == strip_marks(hyp[hi]):
            words.append(WordResult(ref[ri], "TONE", hyp[hi]))
        else:
            words.append(WordResult(ref[ri], "WRONG", hyp[hi]))
    count = {s: sum(1 for w in words if w.status == s) for s in ("CORRECT", "TONE", "WRONG", "MISSED")}
    total = max(len(ref), 1)
    accuracy = round((count["CORRECT"] + 0.5 * count["TONE"]) / total, 3)
    wpm = None
    if duration_ms and duration_ms > 1000:
        wpm = round((count["CORRECT"] + count["TONE"]) / (duration_ms / 60000), 1)
    stars = 3 if accuracy >= 0.95 else 2 if accuracy >= 0.8 else 1 if accuracy >= 0.5 else 0
    tips = []
    if count["TONE"] >= 2:
        tips.append("Con chú ý đọc đúng dấu thanh (sắc, huyền, hỏi, ngã, nặng) nhé.")
    if count["MISSED"] >= max(2, total // 10):
        tips.append("Con đọc chậm lại một chút, nhìn kĩ từng chữ để không bỏ sót nhé.")
    if insertions >= max(2, total // 10):
        tips.append("Con đọc đúng những chữ có trong bài, không thêm chữ nhé.")
    if not tips and accuracy >= 0.95:
        tips.append("Con đọc rất tốt! Lần sau thử đọc diễn cảm hơn nhé.")
    return Assessment(words=words, transcript=transcript, correct=count["CORRECT"], tone_errors=count["TONE"],
                      wrong=count["WRONG"], missed=count["MISSED"], insertions=insertions, accuracy=accuracy,
                      words_per_minute=wpm, stars=stars, tips=tips)
