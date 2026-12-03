import pytest

from app.privacy import PersonalDataDetected, ensure_no_personal_data, scan


@pytest.mark.parametrize("text", ["liên hệ an.nguyen@gmail.com", "SĐT 0912 345 678", "+84912345678",
                                  "CCCD 001203004567", "id 3f2b8c1e-1d2a-4c5b-9e8f-0a1b2c3d4e5f"])
def test_detects_personal_data(text):
    with pytest.raises(PersonalDataDetected):
        ensure_no_personal_data({"user": text})


def test_allows_normal_school_content():
    assert scan({"user": "Lớp 2 – Bài 12: Phép cộng 38 + 25 = 63. Năm 2026 có 365 ngày; 1 000 000 đồng."}) == []
