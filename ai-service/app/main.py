"""AI service của Ươm. Chạy: uvicorn app.main:create_app --factory --reload"""
from __future__ import annotations

import logging

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.config import Settings, get_settings
from app.generation import GenerationService, InvalidModelOutput
from app.llm.base import LLMError, LLMProvider, LLMRateLimited, LLMRefusal
from app.llm.factory import create_provider
from app.privacy import PersonalDataDetected
from app.reading.asr import ASRProvider, create_asr
from app.routers import grading, questions, reading
from app.store import KVStore, create_store
from app.usage import QuotaExceeded, UsageTracker

log = logging.getLogger("uom.ai")


def create_app(settings: Settings | None = None, provider: LLMProvider | None = None,
               store: KVStore | None = None, asr: ASRProvider | None = None) -> FastAPI:
    logging.basicConfig(level=logging.INFO)
    settings = settings or get_settings()
    provider = provider or create_provider(settings)
    store = store or create_store(settings.redis_url)
    if not settings.service_token:
        log.warning("SERVICE_TOKEN chưa đặt – mọi yêu cầu đều được chấp nhận. Chỉ dùng cho dev!")

    app = FastAPI(title="Ươm AI service", version="0.1.0")
    app.state.settings = settings
    app.state.usage = UsageTracker(settings, store)
    app.state.generation = GenerationService(provider, settings, store, app.state.usage)
    app.state.asr = asr or create_asr(settings)
    app.include_router(questions.router)
    app.include_router(grading.router)
    app.include_router(reading.router)

    def error(status: int, code: str, message: str) -> JSONResponse:
        return JSONResponse(status_code=status, content={"code": code, "message": message})

    @app.exception_handler(PersonalDataDetected)
    async def _pii(_: Request, e: PersonalDataDetected):
        log.warning("Chặn yêu cầu có dữ liệu cá nhân: %s", e)
        return error(422, "PERSONAL_DATA", "Yêu cầu có vẻ chứa thông tin cá nhân nên không được gửi tới AI")

    @app.exception_handler(QuotaExceeded)
    async def _quota(_: Request, e: QuotaExceeded):
        return error(429, "QUOTA_EXCEEDED", str(e))

    @app.exception_handler(LLMRateLimited)
    async def _rate(_: Request, e: LLMRateLimited):
        return error(429, "LLM_RATE_LIMITED", "Các dịch vụ AI miễn phí đang quá tải, vui lòng thử lại sau ít phút")

    @app.exception_handler(LLMRefusal)
    async def _refusal(_: Request, e: LLMRefusal):
        return error(422, "MODEL_REFUSED", "AI không xử lý được yêu cầu này, vui lòng điều chỉnh nội dung")

    @app.exception_handler(LLMError)
    async def _llm(_: Request, e: LLMError):
        log.error("Lỗi LLM: %s", e)
        return error(502, "LLM_ERROR", str(e))

    @app.exception_handler(InvalidModelOutput)
    async def _invalid(_: Request, e: InvalidModelOutput):
        log.error("Model trả sai định dạng sau khi thử lại: %s", e)
        return error(502, "INVALID_MODEL_OUTPUT", "AI trả kết quả không hợp lệ, vui lòng thử lại")

    @app.get("/health")
    async def health() -> dict:
        return {"status": "ok", "provider": provider.name, "asr": app.state.asr.name}

    return app

