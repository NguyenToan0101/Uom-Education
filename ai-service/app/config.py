"""Cấu hình đọc từ biến môi trường / file .env."""
from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    # Một hoặc nhiều nhà cung cấp MIỄN PHÍ, phân tách bằng dấu phẩy, thử lần lượt khi nhà cung cấp trước
    # bị giới hạn tần suất / lỗi: gemini | groq | openrouter | ollama | custom | fake
    llm_provider: str = "gemini,groq"
    llm_timeout_seconds: float = 120.0
    #: json_object (mặc định, hỗ trợ rộng) | json_schema (ràng buộc chặt, chỉ một số model) | none
    llm_json_mode: str = "json_object"
    llm_temperature: float = 0.6

    # Google Gemini – gói miễn phí tại https://aistudio.google.com/apikey
    gemini_api_key: str = ""
    gemini_model: str = "gemini-flash-latest"
    # Groq – gói miễn phí tại https://console.groq.com/keys
    groq_api_key: str = ""
    groq_model: str = "llama-3.3-70b-versatile"
    # OpenRouter – các model có hậu tố ":free"
    openrouter_api_key: str = ""
    openrouter_model: str = "meta-llama/llama-3.3-70b-instruct:free"
    # Ollama chạy trên máy (miễn phí hoàn toàn, dữ liệu không rời máy chủ)
    ollama_base_url: str = "http://localhost:11434/v1"
    ollama_model: str = "qwen2.5:7b"
    # Bất kỳ máy chủ tương thích OpenAI nào khác (vLLM, LM Studio, LocalAI…)
    custom_base_url: str = ""
    custom_api_key: str = ""
    custom_model: str = ""

    # Nhận dạng giọng nói cho Luyện đọc: fake | groq | custom (máy chủ tương thích OpenAI /audio/transcriptions,
    # ví dụ faster-whisper-server/speaches tự host – giọng đọc của trẻ không rời hạ tầng của trường).
    asr_provider: str = "fake"
    asr_base_url: str = ""
    asr_api_key: str = ""
    asr_model: str = "whisper-large-v3"

    service_token: str = ""
    redis_url: str = ""
    #: Gói miễn phí giới hạn theo SỐ YÊU CẦU, nên hạn mức cũng tính theo số lần gọi LLM / trường / tháng.
    monthly_request_quota_per_school: int = 3000
    cache_ttl_seconds: int = 7 * 24 * 3600
    max_format_retries: int = 2


@lru_cache
def get_settings() -> Settings:
    return Settings()
