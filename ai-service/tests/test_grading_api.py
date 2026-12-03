H = {"X-Service-Token": "secret"}
REQ = {"school_id": "s1", "subject_name": "Tiếng Việt", "grade_level": 3, "stem": "Viết 2 câu về mùa xuân.",
       "rubric": [{"criterion": "Đúng chủ đề", "points": 1}, {"criterion": "Câu đúng ngữ pháp", "points": 1}],
       "student_answer": "Mùa xuân hoa đào nở. Em rất thích mùa xuân."}


def out(s1=1, s2=0.6):
    return {"criteria": [{"criterion": "Đúng chủ đề", "score": s1, "comment": "ok"},
                         {"criterion": "Câu đúng ngữ pháp", "score": s2, "comment": "ok"}],
            "feedback_for_student": "Con viết hay lắm!", "confidence": "high"}


def test_suggests_scores_rounded_to_quarter(client, fake):
    fake.push(out())
    r = client.post("/grading/essay", json=REQ, headers=H)
    assert r.status_code == 200, r.text
    body = r.json()
    assert body["total"] == 1.5 and body["max_total"] == 2
    assert "<bai_lam>" in fake.requests[0].messages[0]["content"]


def test_retries_when_score_exceeds_criterion_max(client, fake):
    fake.push(out(s1=5)); fake.push(out())
    r = client.post("/grading/essay", json=REQ, headers=H)
    assert r.status_code == 200 and len(fake.requests) == 2


def test_blank_answer_needs_no_llm(client, fake):
    r = client.post("/grading/essay", json={**REQ, "student_answer": "  "}, headers=H)
    assert r.json()["total"] == 0 and fake.requests == []


def test_personal_data_in_answer_is_blocked(client, fake):
    r = client.post("/grading/essay", json={**REQ, "student_answer": "Gọi mẹ em số 0912345678"}, headers=H)
    assert r.status_code == 422 and r.json()["code"] == "PERSONAL_DATA"
