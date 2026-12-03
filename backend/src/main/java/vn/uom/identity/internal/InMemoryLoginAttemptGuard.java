package vn.uom.identity.internal;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.SecurityProperties;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Chỉ dùng cho test hoặc triển khai một instance (uom.security.login-guard=memory). */
@Component
@ConditionalOnProperty(name = "uom.security.login-guard", havingValue = "memory")
class InMemoryLoginAttemptGuard implements LoginAttemptGuard {
    private record Failures(int count, Instant until) {}

    private final ConcurrentHashMap<String, Failures> failures = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, AtomicInteger> rates = new ConcurrentHashMap<>();
    private final SecurityProperties props;
    private final Clock clock;

    InMemoryLoginAttemptGuard(SecurityProperties props, Clock clock) {
        this.props = props;
        this.clock = clock;
    }

    @Override
    public void ensureNotLocked(String accountKey) {
        Failures f = current(accountKey);
        if (f != null && f.count() >= props.loginMaxFailures()) {
            throw RedisLoginAttemptGuard.locked(f.until().getEpochSecond() - clock.instant().getEpochSecond());
        }
    }

    @Override
    public int recordFailure(String accountKey) {
        Instant until = clock.instant().plus(props.loginLockDuration());
        Failures f = failures.compute(accountKey, (k, old) -> {
            int prev = (old == null || old.until().isBefore(clock.instant())) ? 0 : old.count();
            return new Failures(prev + 1, until);
        });
        return Math.max(0, props.loginMaxFailures() - f.count());
    }

    @Override
    public void reset(String accountKey) {
        failures.remove(accountKey);
    }

    @Override
    public void checkRate(String bucket, int maxPerMinute) {
        String key = bucket + ":" + clock.millis() / 60_000;
        if (rates.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet() > maxPerMinute) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Thao tác quá nhanh, vui lòng thử lại sau ít phút");
        }
    }

    private Failures current(String key) {
        Failures f = failures.get(key);
        if (f != null && f.until().isBefore(clock.instant())) {
            failures.remove(key, f);
            return null;
        }
        return f;
    }
}
