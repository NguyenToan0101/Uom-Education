package vn.uom.shared.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("uom.security")
public record SecurityProperties(
        String jwtSecret,
        Duration studentTokenTtl,
        Duration adultTokenTtl,
        int loginMaxFailures,
        Duration loginLockDuration,
        String loginGuard) {
}
