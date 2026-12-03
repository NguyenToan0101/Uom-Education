from app.reading.assess import assess, strip_marks, tokens

H = {"X-Service-Token": "secret"}


def test_tokens_and_marks():
    assert tokens("Mẹ ơi, con đi học!") == ["Mẹ", "ơi", "con", "đi", "học"]
    assert strip_marks("Đường") == "duong"


def test_classifies_each_syllable():
    a = assess("Bé đi học cùng mẹ", "bé đi hoc mẹ mẹ", duration_ms=6000)
    assert [w.status for w in a.words] == ["CORRECT", "CORRECT", "TONE", "MISSED", "CORRECT"] or \
        [w.status for w in a.words] == ["CORRECT", "CORRECT", "TONE", "WRONG", "CORRECT"]
    assert a.words[2].heard == "hoc"
    assert 0 < a.accuracy < 1


def test_perfect_reading_three_stars():
    a = assess("Trời hôm nay đẹp quá.", "trời hôm nay đẹp quá", duration_ms=3000)
    assert a.accuracy == 1 and a.stars == 3 and a.words_per_minute == 100.0


def test_missed_and_inserted():
    a = assess("một hai ba bốn", "một à ba", duration_ms=None)
    statuses = [w.status for w in a.words]
    assert statuses.count("CORRECT") == 2 and a.words_per_minute is None
    assert a.missed + a.wrong == 2


def test_assess_endpoint(client, asr):
    asr.push("bé đi học")
    r = client.post("/reading/assess", headers=H,
                    data={"reference_text": "Bé đi học", "duration_ms": "2000", "school_id": "s1"},
                    files={"audio": ("a.webm", b"\x1a\x45\xdf\xa3fake", "audio/webm;codecs=opus")})
    assert r.status_code == 200, r.text
    assert r.json()["accuracy"] == 1 and r.json()["asr"] == "fake"


def test_rejects_non_audio(client):
    r = client.post("/reading/assess", headers=H, data={"reference_text": "x", "school_id": "s1"},
                    files={"audio": ("a.txt", b"hi", "text/plain")})
    assert r.status_code == 415
