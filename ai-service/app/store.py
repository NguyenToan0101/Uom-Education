"""Kho khóa-giá trị cho cache kết quả AI và bộ đếm chi phí: Redis nếu có REDIS_URL, ngược lại bộ nhớ tiến trình."""
from __future__ import annotations

import time
from typing import Protocol


class KVStore(Protocol):
    async def get(self, key: str) -> str | None: ...
    async def set(self, key: str, value: str, ttl_seconds: int) -> None: ...
    async def incr_float(self, key: str, amount: float, ttl_seconds: int) -> float: ...


class MemoryStore:
    def __init__(self):
        self._data: dict[str, tuple[str, float]] = {}

    async def get(self, key: str) -> str | None:
        v = self._data.get(key)
        if v is None or v[1] < time.time():
            self._data.pop(key, None)
            return None
        return v[0]

    async def set(self, key: str, value: str, ttl_seconds: int) -> None:
        self._data[key] = (value, time.time() + ttl_seconds)

    async def incr_float(self, key: str, amount: float, ttl_seconds: int) -> float:
        cur = float(await self.get(key) or 0.0) + amount
        await self.set(key, repr(cur), ttl_seconds)
        return cur


class RedisStore:
    def __init__(self, url: str):
        import redis.asyncio as redis

        self._r = redis.from_url(url, decode_responses=True)

    async def get(self, key: str) -> str | None:
        return await self._r.get(key)

    async def set(self, key: str, value: str, ttl_seconds: int) -> None:
        await self._r.set(key, value, ex=ttl_seconds)

    async def incr_float(self, key: str, amount: float, ttl_seconds: int) -> float:
        pipe = self._r.pipeline()
        pipe.incrbyfloat(key, amount)
        pipe.expire(key, ttl_seconds)
        value, _ = await pipe.execute()
        return float(value)


def create_store(redis_url: str) -> KVStore:
    return RedisStore(redis_url) if redis_url else MemoryStore()
