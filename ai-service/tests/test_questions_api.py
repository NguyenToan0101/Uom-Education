REQUEST = {
    "school_id": "school-1",
    "subject_code": "TOAN",
    "subject_name": "Toán",
    "grade_level": 2,
    "book_series": "Kết nối tri thức với cuộc sống",
    "topic_title": "Phép cộng, phép trừ trong phạm vi 20",
    "lesson_title": "Bài toán về thêm, bớt một số đơn vị",
    "skills": [{"code": "TOAN.2.PT.03", "description": "Giải bài toán thực tế một bước liên quan đến phép cộng, phép trừ."}],
    "question_types": ["SINGLE_CHOICE", "FILL_BLANK"],
    "count": 2,
}

EMPTY = {"options": [], "right_options": [], "correct_option_ids": [], "statements": [], "pairs": [],
         "correct_order": [], "blanks": [], "sample_answer": ""}

VALID_OUTPUT = {"questions": [
    {**EMPTY, "type": "SINGLE_CHOICE", "level": "M2", "skill_code": "TOAN.2.PT.03",
     "stem": "Lan có 9 cái kẹo, mẹ cho Lan thêm 4 cái kẹo. Hỏi Lan có tất cả bao nhiêu cái kẹo?",
     "options": [{"id": "a", "text": "12 cái kẹo"}, {"id": "b", "text": "13 cái kẹo"}, {"id": "c", "text": "5 cái kẹo"}],
     "correct_option_ids": ["b"], "explanation": "9 + 4 = 13", "math_check": {"expression": "9 + 4", "answer": "13"}},
    {**EMPTY, "type": "FILL_BLANK", "level": "M1", "skill_code": "TOAN.2.PT.03",
     "stem": "Trên cành có 15 con chim, 6 con bay đi. Trên cành còn {{b1}} con chim.",
     "blanks": [{"id": "b1", "accepted": ["9"]}], "explanation": "15 − 6 = 9",
     "math_check": {"expression": "15 - 6", "answer": "8"}},
]}

H = {"X-Service-Token": "secret"}


def test_suggest_returns_checked_questions_in_backend_format(client, fake):
    fake.push(VALID_OUTPUT)
    r = client.post("/questions/suggest", json=REQUEST, headers=H)
    assert r.status_code == 200, r.text
    body = r.json()
    assert body["template"] == "question_suggest@v1"
    q1, q2 = body["questions"]
    assert q1["body"]["correctOptionId"] == "b" and q1["warnings"] == []
    assert q2["body"]["blanks"] == {"b1": ["9"]}
    # AI ghi 8 nhưng tính lại được 9 → cảnh báo, câu vẫn được trả về
    assert [w["code"] for w in q2["warnings"]] == ["MATH_ANSWER_MISMATCH"]


def test_requires_service_token(client):
    assert client.post("/questions/suggest", json=REQUEST).status_code == 401


def test_personal_data_never_reaches_llm(client, fake):
    r = client.post("/questions/suggest", json={**REQUEST, "context_text": "Gửi kết quả về me.an@gmail.com"}, headers=H)
    assert r.status_code == 422 and r.json()["code"] == "PERSONAL_DATA"
    assert fake.requests == []


def test_validation_errors(client):
    assert client.post("/questions/suggest", json={**REQUEST, "grade_level": 7}, headers=H).status_code == 422
    assert client.post("/questions/suggest", json={**REQUEST, "skills": []}, headers=H).status_code == 422


def test_health(client):
    assert client.get("/health").json()["provider"] == "fake"
