package vn.uom.identity.internal;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.SecurityProperties;

import java.time.Clock;
import java.time.Duration;

@Component
@ConditionalOnProperty(name = "uom.security.login-guard", havingValue = "redis", matchIfMissing = true)
class RedisLoginAttemptGuard implements LoginAttemptGuard {
    private final StringRedisTemplate redis;
    private final SecurityProperties props;
    private final Clock clock;

    RedisLoginAttemptGuard(StringRedisTemplate redis, SecurityProperties props, Clock clock) {
        this.redis = redis;
        this.props = props;
        this.clock = clock;
    }

    @Override
    public void ensureNotLocked(String accountKey) {
        String v = redis.opsForValue().get(failKey(accountKey));
        if (v != null && Integer.parseInt(v) >= props.loginMaxFailures()) {
            Long ttl = redis.getExpire(failKey(accountKey));
            throw locked(ttl == null || ttl < 0 ? props.loginLockDuration().toSeconds() : ttl);
        }
    }

    @Override
    public int recordFailure(String accountKey) {
        String key = failKey(accountKey);
        Long count = redis.opsForValue().increment(key);
        // Mỗi lần sai gia hạn cửa sổ: khóa kéo dài lockDuration kể từ lần sai cuối.
        redis.expire(key, props.loginLockDuration());
        return Math.max(0, props.loginMaxFailures() - (count == null ? 0 : count.intValue()));
    }

    @Override
    public void reset(String accountKey) {
        redis.delete(failKey(accountKey));
    }

    @Override
    public void checkRate(String bucket, int maxPerMinute) {
        long minute = clock.millis() / 60_000;
        String key = "rate:" + bucket + ":" + minute;
        Long n = redis.opsForValue().increment(key);
        if (n != null && n == 1) redis.expire(key, Duration.ofSeconds(70));
        if (n != null && n > maxPerMinute) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Thao tác quá nhanh, vui lòng thử lại sau ít phút");
        }
    }

    private static String failKey(String accountKey) {
        return "login:fail:" + accountKey;
    }

    static ApiException locked(long seconds) {
        long minutes = Math.max(1, (seconds + 59) / 60);
        return new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                "Con đã thử sai nhiều lần. Hãy đợi " + minutes + " phút hoặc nhờ thầy cô mở khóa nhé!");
    }
}
