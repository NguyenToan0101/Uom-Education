package vn.uom.rewards;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param starsPerCorrect số sao cho mỗi câu trả lời đúng (lần đầu ghi nhận) */
@ConfigurationProperties("uom.rewards")
public record RewardsProperties(int starsPerCorrect) {}
