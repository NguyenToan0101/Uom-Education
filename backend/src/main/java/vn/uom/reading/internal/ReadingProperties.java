package vn.uom.reading.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param audioRetentionDays âm thanh bài đọc tự xóa sau N ngày (mặc định 7) */
@ConfigurationProperties("uom.reading")
public record ReadingProperties(int audioRetentionDays) {
    public ReadingProperties {
        if (audioRetentionDays <= 0) audioRetentionDays = 7;
    }
}
