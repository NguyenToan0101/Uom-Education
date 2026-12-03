from app.qa.question_checks import check_batch, similarity


def q(**over):
    base = {
        "type": "SINGLE_CHOICE", "level": "M2", "skill_code": "TOAN.2.PT.03",
        "stem": "Lan có 9 cái kẹo, mẹ cho thêm 4 cái. Hỏi Lan có bao nhiêu cái kẹo?",
        "options": [{"id": "a", "text": "12 cái kẹo"}, {"id": "b", "text": "13 cái kẹo"}, {"id": "c", "text": "5 cái kẹo"}],
        "right_options": [], "correct_option_ids": ["b"], "statements": [], "pairs": [], "correct_order": [],
        "blanks": [], "sample_answer": "", "explanation": "9 + 4 = 13",
        "math_check": {"expression": "9 + 4", "answer": "13"},
    }
    base.update(over)
    return base


def check(*qs, **kw):
    return check_batch(list(qs), grade=2, subject_code="TOAN", allowed_skill_codes={"TOAN.2.PT.03"}, **kw)


def codes(c):
    return {w.code for w in c.warnings}


def test_clean_question_has_no_warnings_and_backend_body():
    [c] = check(q())
    assert c.warnings == []
    assert c.body["correctOptionId"] == "b"
    assert c.body["type"] == "SINGLE_CHOICE"
    assert c.verification == {"expression": "9 + 4", "computed": "13"}


def test_ai_answer_is_recomputed_not_trusted():
    [c] = check(q(correct_option_ids=["a"], math_check={"expression": "9 + 4", "answer": "12"}))
    assert {"MATH_ANSWER_MISMATCH", "MATH_KEY_MISMATCH", "MATH_SECOND_KEY"} <= codes(c)


def test_single_choice_must_have_exactly_one_key():
    [c] = check(q(correct_option_ids=["a", "b"]))
    assert "SINGLE_KEY" in codes(c)


def test_out_of_scope_skill_and_grade_scope():
    [c] = check(q(skill_code="TOAN.3.XX", math_check={"expression": "3 * 4", "answer": "12"},
                  options=[{"id": "a", "text": "12"}, {"id": "b", "text": "7"}, {"id": "c", "text": "1"}],
                  correct_option_ids=["a"]))
    assert {"SKILL_OUT_OF_SCOPE", "MATH_SCOPE"} <= codes(c)


def test_duplicates_flagged_not_removed():
    stem = "Lan có 9 cái kẹo, mẹ cho thêm 4 cái. Hỏi Lan có bao nhiêu cái kẹo?"
    out = check(q(), q(stem=stem.replace("Lan", "Mai")), existing_stems=["Một câu khác hẳn về đo độ dài bằng gang tay"])
    assert len(out) == 2
    assert "DUPLICATE" in codes(out[1])
    assert similarity("Hôm nay trời đẹp", "hôm nay  trời đẹp!") == 1.0


def test_fill_blank_and_sensitive_words():
    [c] = check(q(type="FILL_BLANK", stem="9 + {{b1}} = 15 và {{b2}}", options=[], correct_option_ids=[],
                  blanks=[{"id": "b1", "accepted": ["6"]}], math_check={"expression": "", "answer": ""}))
    assert "BLANKS_MISMATCH" in codes(c)
    [c] = check(q(stem="Bố mua 2 chai rượu và 3 chai nước. Hỏi có mấy chai?"))
    assert "SENSITIVE_WORD" in codes(c)
