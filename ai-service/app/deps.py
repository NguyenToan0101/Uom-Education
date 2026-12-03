"""Phụ thuộc dùng chung cho router: xác thực giữa các service và truy cập các thành phần trong app.state."""
from __future__ import annotations

import hmac
import logging

from fastapi import Header, HTTPException, Request

from app.config import Settings
from app.generation import GenerationService

log = logging.getLogger(__name__)


def require_service_token(request: Request, x_service_token: str = Header(default="")) -> None:
    settings: Settings = request.app.state.settings
    if not settings.service_token:
        return  # dev: chưa đặt SERVICE_TOKEN (main.py đã cảnh báo khi khởi động)
    if not hmac.compare_digest(x_service_token.encode(), settings.service_token.encode()):
        raise HTTPException(status_code=401, detail={"code": "UNAUTHORIZED", "message": "Sai service token"})


def generation(request: Request) -> GenerationService:
    return request.app.state.generation
