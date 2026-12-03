"""POST /reading/assess – nhận âm thanh bài đọc + văn bản bài, trả kết quả từng tiếng. Không lưu âm thanh."""
from __future__ import annotations

from dataclasses import asdict

from fastapi import APIRouter, Depends, File, Form, HTTPException, Request, UploadFile

from app.deps import require_service_token
from app.reading.assess import assess

router = APIRouter(prefix="/reading", tags=["reading"], dependencies=[Depends(require_service_token)])

MAX_AUDIO_BYTES = 10 * 1024 * 1024
ALLOWED_TYPES = ("audio/webm", "audio/ogg", "audio/wav", "audio/x-wav", "audio/mpeg", "audio/mp4", "audio/m4a",
                 "audio/x-m4a", "audio/aac")


@router.post("/assess")
async def assess_reading(request: Request, audio: UploadFile = File(...), reference_text: str = Form(max_length=5000),
                         duration_ms: int | None = Form(default=None), school_id: str = Form(max_length=64)) -> dict:
    content_type = (audio.content_type or "").split(";")[0].strip()
    if content_type not in ALLOWED_TYPES:
        raise HTTPException(415, detail={"code": "UNSUPPORTED_AUDIO", "message": f"Định dạng âm thanh {content_type}"})
    data = await audio.read(MAX_AUDIO_BYTES + 1)
    if len(data) > MAX_AUDIO_BYTES:
        raise HTTPException(413, detail={"code": "AUDIO_TOO_LARGE", "message": "Bản ghi quá dài"})
    await request.app.state.usage.ensure_quota(school_id)
    asr = request.app.state.asr
    transcript = await asr.transcribe(data, audio.filename or "doc.webm", content_type)
    result = assess(reference_text, transcript, duration_ms)
    return {**asdict(result), "asr": asr.name}
