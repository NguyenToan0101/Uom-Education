from app.config import Settings
from app.llm.base import LLMProvider
from app.llm.chain import ChainProvider
from app.llm.openai_compat import EndpointConfig, OpenAICompatibleProvider


def endpoint_config(name: str, s: Settings) -> EndpointConfig:
    common = {"json_mode": s.llm_json_mode, "temperature": s.llm_temperature, "timeout": s.llm_timeout_seconds}
    if name == "gemini":
        return EndpointConfig("gemini", "https://generativelanguage.googleapis.com/v1beta/openai",
                              s.gemini_api_key, s.gemini_model, **common)
    if name == "groq":
        return EndpointConfig("groq", "https://api.groq.com/openai/v1", s.groq_api_key, s.groq_model, **common)
    if name == "openrouter":
        return EndpointConfig("openrouter", "https://openrouter.ai/api/v1", s.openrouter_api_key, s.openrouter_model,
                              extra_headers=(("X-Title", "Uom"),), **common)
    if name == "ollama":
        return EndpointConfig("ollama", s.ollama_base_url, "", s.ollama_model, **common)
    if name == "custom":
        if not s.custom_base_url or not s.custom_model:
            raise ValueError("LLM custom cần CUSTOM_BASE_URL và CUSTOM_MODEL")
        return EndpointConfig("custom", s.custom_base_url, s.custom_api_key, s.custom_model, **common)
    raise ValueError(f"LLM_PROVIDER không hỗ trợ: {name}")


def create_provider(settings: Settings) -> LLMProvider:
    names = [n.strip().lower() for n in settings.llm_provider.split(",") if n.strip()]
    if names == ["fake"]:
        from app.llm.fake_provider import FakeProvider

        return FakeProvider()
    providers: list[LLMProvider] = [OpenAICompatibleProvider(endpoint_config(n, settings)) for n in names]
    return providers[0] if len(providers) == 1 else ChainProvider(providers)
