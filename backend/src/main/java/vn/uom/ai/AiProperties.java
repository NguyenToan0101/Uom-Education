package vn.uom.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** @param serviceToken header X-Service-Token gửi tới AI service */
@ConfigurationProperties("uom.ai")
public record AiProperties(String baseUrl, String serviceToken, Duration timeout) {
    public AiProperties {
        if (timeout == null) timeout = Duration.ofSeconds(120);
    }
}
