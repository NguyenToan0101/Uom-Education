import pytest
import sympy

from app.qa import math_verify as mv


def test_exact_arithmetic():
    assert mv.evaluate("9 + 4").value == 13
    assert mv.evaluate("(15 - 9) × 2").value == 12
    assert mv.evaluate("7 : 2").value == sympy.Rational(7, 2)
    assert mv.evaluate("0,1 + 0,2").value == sympy.Rational(3, 10)   # không có sai số dấu phẩy động


@pytest.mark.parametrize("expr", ["__import__('os').system('x')", "a + 1", "2 ** 10", "[1, 2]", "1 if 1 else 2"])
def test_rejects_anything_but_arithmetic(expr):
    with pytest.raises(mv.UnsafeExpression):
        mv.evaluate(expr)


def test_division_by_zero():
    with pytest.raises(mv.UnsafeExpression):
        mv.evaluate("5 / 0")


def test_parse_number_vietnamese_formats():
    assert mv.parse_number("13 cái kẹo") == 13
    assert mv.parse_number("1 000 đồng") == 1000
    assert mv.parse_number("1.000") == 1000
    assert mv.parse_number("12,5 kg") == sympy.Rational(25, 2)
    assert mv.parse_number("không có số") is None


def test_grade1_scope():
    w = mv.grade_warnings(mv.evaluate("60 + 50"), 1)
    assert any("vượt phạm vi lớp 1" in x for x in w)
    assert any("×" in x or "*" in x for x in mv.grade_warnings(mv.evaluate("3 * 4"), 1))
    assert any("số âm" in x for x in mv.grade_warnings(mv.evaluate("5 - 8 + 10"), 1))


def test_grade2_tables_only():
    assert mv.grade_warnings(mv.evaluate("5 * 7"), 2) == []
    assert mv.grade_warnings(mv.evaluate("20 / 2"), 2) == []
    assert any("ngoài bảng nhân" in x for x in mv.grade_warnings(mv.evaluate("3 * 4"), 2))
    assert any("ngoài bảng chia" in x for x in mv.grade_warnings(mv.evaluate("18 / 3"), 2))
    assert any("ngoài bảng chia" in x for x in mv.grade_warnings(mv.evaluate("17 / 2"), 2))


def test_grade3_divisor_and_fraction():
    w = mv.grade_warnings(mv.evaluate("100 / 25"), 3)
    assert any("số có một chữ số" in x for x in w)
    assert any("phân số" in x for x in mv.grade_warnings(mv.evaluate("10 / 4"), 3))
    assert mv.grade_warnings(mv.evaluate("10 / 4"), 4) == []
