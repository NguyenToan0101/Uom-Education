"""Kiểm tra toán học cho câu hỏi do AI sinh: TÍNH LẠI đáp án bằng code (sympy, số hữu tỉ chính xác),
không tin đáp án do AI tự đưa; phát hiện số liệu vượt phạm vi lớp hoặc vô lý.

Biểu thức được phân tích bằng AST với danh sách trắng (chỉ số và + - * / ngoặc) – không bao giờ eval chuỗi.
"""
from __future__ import annotations

import ast
import re
from dataclasses import dataclass, field

import sympy

#: Phạm vi theo lớp (rút gọn từ CT môn Toán GDPT 2018). Đây là heuristic để CẢNH BÁO, chỉnh được.
GRADE_RULES: dict[int, dict] = {
    1: {"max_number": 100, "ops": {"+", "-"}, "fractions": False},
    # Lớp 2: nhân/chia chỉ trong bảng 2 và bảng 5.
    2: {"max_number": 1000, "ops": {"+", "-", "*", "/"}, "fractions": False, "tables": {2, 5}},
    3: {"max_number": 100_000, "ops": {"+", "-", "*", "/"}, "fractions": False, "max_divisor": 9},
    4: {"max_number": 1_000_000_000, "ops": {"+", "-", "*", "/"}, "fractions": True},
    5: {"max_number": 1_000_000_000, "ops": {"+", "-", "*", "/"}, "fractions": True},
}

_OPS = {ast.Add: "+", ast.Sub: "-", ast.Mult: "*", ast.Div: "/"}


class UnsafeExpression(ValueError):
    pass


@dataclass
class Trace:
    value: sympy.Rational
    ops: set[str] = field(default_factory=set)
    numbers: list[sympy.Rational] = field(default_factory=list)          # toán hạng + kết quả trung gian
    products: list[tuple[sympy.Rational, sympy.Rational]] = field(default_factory=list)
    divisions: list[tuple[sympy.Rational, sympy.Rational]] = field(default_factory=list)


def normalize_expression(expr: str) -> str:
    s = expr.strip()
    s = s.replace("×", "*").replace("÷", "/").replace(":", "/").replace("−", "-").replace("–", "-")
    s = re.sub(r"(?<=\d)\s*[xX]\s*(?=\d)", "*", s)
    s = re.sub(r"(?<=\d),(?=\d)", ".", s)       # dấu phẩy thập phân kiểu Việt Nam
    return s


def evaluate(expr: str) -> Trace:
    try:
        tree = ast.parse(normalize_expression(expr), mode="eval")
    except SyntaxError as e:
        raise UnsafeExpression(f"Biểu thức không đọc được: {expr!r}") from e
    trace = Trace(value=sympy.Integer(0))
    trace.value = _eval(tree.body, trace)
    return trace


def _eval(node: ast.AST, t: Trace) -> sympy.Rational:
    if isinstance(node, ast.Constant) and isinstance(node.value, (int, float)) and not isinstance(node.value, bool):
        v = sympy.Rational(str(node.value))
        t.numbers.append(v)
        return v
    if isinstance(node, ast.UnaryOp) and isinstance(node.op, (ast.USub, ast.UAdd)):
        v = _eval(node.operand, t)
        return -v if isinstance(node.op, ast.USub) else v
    if isinstance(node, ast.BinOp) and type(node.op) in _OPS:
        a, b = _eval(node.left, t), _eval(node.right, t)
        op = _OPS[type(node.op)]
        t.ops.add(op)
        if op == "+":
            r = a + b
        elif op == "-":
            r = a - b
        elif op == "*":
            t.products.append((a, b))
            r = a * b
        else:
            if b == 0:
                raise UnsafeExpression("Chia cho 0")
            t.divisions.append((a, b))
            r = sympy.Rational(a, b)
        t.numbers.append(r)
        return r
    raise UnsafeExpression(f"Phần tử không được phép trong biểu thức: {type(node).__name__}")


_NUMBER = re.compile(r"-?\d{1,3}(?:[ .]\d{3})+(?:,\d+)?|-?\d+(?:[.,]\d+)?")


def parse_number(text: str | None) -> sympy.Rational | None:
    """Lấy số đầu tiên trong chuỗi: "13 cái kẹo" → 13; "1 000" / "1.000" → 1000; "12,5" → 12.5."""
    if not text:
        return None
    m = _NUMBER.search(text)
    if not m:
        return None
    s = m.group(0)
    if re.fullmatch(r"-?\d{1,3}(?:[ .]\d{3})+(?:,\d+)?", s):
        s = s.replace(" ", "").replace(".", "").replace(",", ".")
    else:
        s = s.replace(",", ".")
    try:
        return sympy.Rational(s)
    except (TypeError, ValueError):
        return None


def fmt(v: sympy.Rational) -> str:
    return str(v.p) if v.q == 1 else f"{v.p}/{v.q}"


def grade_warnings(trace: Trace, grade: int) -> list[str]:
    rules = GRADE_RULES.get(grade)
    if not rules:
        return []
    w: list[str] = []
    if extra := trace.ops - rules["ops"]:
        w.append(f"Dùng phép tính {', '.join(sorted(extra))} chưa học ở lớp {grade}")
    if any(n < 0 for n in trace.numbers):
        w.append("Có số âm (kể cả kết quả trung gian) – ngoài chương trình tiểu học")
    if (biggest := max((abs(n) for n in trace.numbers), default=0)) > rules["max_number"]:
        w.append(f"Số {fmt(biggest)} vượt phạm vi lớp {grade} (tối đa {rules['max_number']:,})".replace(",", "."))
    if not rules["fractions"] and any(n.q != 1 for n in trace.numbers):
        w.append(f"Kết quả không phải số tự nhiên – lớp {grade} chưa học phân số/số thập phân")
    if tables := rules.get("tables"):
        for a, b in trace.products:
            if not ((a in tables and 0 <= b <= 10) or (b in tables and 0 <= a <= 10)):
                w.append(f"Phép nhân {fmt(a)} × {fmt(b)} nằm ngoài bảng nhân {', '.join(map(str, sorted(tables)))}")
        for a, b in trace.divisions:
            q = sympy.Rational(a, b)
            if b not in tables or q.q != 1 or q > 10:
                w.append(f"Phép chia {fmt(a)} : {fmt(b)} nằm ngoài bảng chia {', '.join(map(str, sorted(tables)))}")
    if (max_div := rules.get("max_divisor")) is not None:
        for _, b in trace.divisions:
            if abs(b) > max_div:
                w.append(f"Số chia {fmt(b)} lớn hơn {max_div} – lớp {grade} chỉ chia cho số có một chữ số")
    return w
