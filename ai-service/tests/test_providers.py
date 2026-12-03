import asyncio
import json

import httpx
import pytest
import respx

from app.config import Settings
from app.llm.base import LLMError, LLMRateLimited, LLMRefusal, LLMRequest, LLMResult, LLMTruncated
from app.llm.chain import ChainProvider
from app.llm.factory import create_provider
from app.llm.openai_compat import EndpointConfig, OpenAICompatibleProvider, strip_fences

REQ = LLMRequest(system="sys", messages=[{"role": "user", "content": "hi"}],
                 output_schema={"type": "object", "properties": {"a": {"type": "integer"}}})
CFG = EndpointConfig("groq", "https://api.test/v1", "k", "m1")


def ok(content='{"a": 1}', finish="stop"):
    return httpx.Response(200, json={"id": "r1", "model": "m1", "choices": [
        {"message": {"content": content}, "finish_reason": finish}], "usage": {"prompt_tokens": 7, "completion_tokens": 3}})


@respx.mock
def test_sends_schema_in_prompt_and_json_mode():
    route = respx.post("https://api.test/v1/chat/completions").mock(return_value=ok())
    res = asyncio.run(OpenAICompatibleProvider(CFG).generate_json(REQ))
    body = json.loads(route.calls[0].request.content)
    assert body["response_format"] == {"type": "json_object"}
    assert '"properties"' in body["messages"][0]["content"]
    assert route.calls[0].request.headers["Authorization"] == "Bearer k"
    assert res.text == '{"a": 1}' and res.model == "groq/m1" and res.usage.input_tokens == 7


@respx.mock
def test_falls_back_without_response_format_when_unsupported():
    route = respx.post("https://api.test/v1/chat/completions").mock(side_effect=[
        httpx.Response(400, text='{"error": "response_format is not supported"}'), ok()])
    p = OpenAICompatibleProvider(CFG)
    asyncio.run(p.generate_json(REQ))
    assert "response_format" not in json.loads(route.calls[1].request.content)


@respx.mock
@pytest.mark.parametrize("resp,exc", [
    (httpx.Response(429, text="slow down"), LLMRateLimited),
    (httpx.Response(401, text="bad key"), LLMError),
    (ok(finish="length"), LLMTruncated),
    (ok(finish="content_filter"), LLMRefusal),
    (httpx.Response(200, json={"choices": []}), LLMRefusal),
])
def test_maps_errors(resp, exc):
    respx.post("https://api.test/v1/chat/completions").mock(return_value=resp)
    with pytest.raises(exc):
        asyncio.run(OpenAICompatibleProvider(CFG).generate_json(REQ))


def test_strip_fences():
    assert strip_fences('```json\n{"a":1}\n```') == '{"a":1}'
    assert strip_fences(' {"a":1} ') == '{"a":1}'


class Stub:
    def __init__(self, name, outcomes):
        self.name, self.outcomes, self.calls = name, list(outcomes), 0

    async def generate_json(self, req):
        self.calls += 1
        o = self.outcomes.pop(0)
        if isinstance(o, Exception):
            raise o
        return LLMResult(text=o, model=self.name)


def test_chain_skips_rate_limited_provider_during_cooldown():
    now = [0.0]
    a = Stub("a", [LLMRateLimited("hết hạn mức"), "x"])
    b = Stub("b", ["1", "2"])
    chain = ChainProvider([a, b], cooldown_seconds=60, clock=lambda: now[0])
    assert asyncio.run(chain.generate_json(REQ)).model == "b"
    assert asyncio.run(chain.generate_json(REQ)).model == "b" and a.calls == 1   # a đang bị tạm bỏ qua
    now[0] = 61
    assert asyncio.run(chain.generate_json(REQ)).model == "a"


def test_chain_raises_when_all_fail():
    chain = ChainProvider([Stub("a", [LLMError("x")]), Stub("b", [LLMRateLimited("hết hạn mức")])])
    with pytest.raises(LLMError):
        asyncio.run(chain.generate_json(REQ))


def test_factory_builds_chain_of_free_providers():
    p = create_provider(Settings(_env_file=None, llm_provider="gemini, groq"))
    assert p.name == "gemini,groq"
    single = create_provider(Settings(_env_file=None, llm_provider="ollama"))
    assert single.cfg.base_url.startswith("http://localhost:11434")
    with pytest.raises(ValueError):
        create_provider(Settings(_env_file=None, llm_provider="paid-thing"))
