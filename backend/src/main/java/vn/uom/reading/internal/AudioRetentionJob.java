package vn.uom.reading.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.uom.shared.storage.BlobStore;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Xóa âm thanh luyện đọc quá hạn lưu (mặc định 7 ngày). Chạy mỗi giờ, mỗi lần tối đa 500 bản ghi. */
@Component
class AudioRetentionJob {
    private static final Logger log = LoggerFactory.getLogger(AudioRetentionJob.class);

    private final ReadingAttemptRepository attempts;
    private final BlobStore blobs;
    private final ReadingProperties props;
    private final Clock clock;

    AudioRetentionJob(ReadingAttemptRepository attempts, BlobStore blobs, ReadingProperties props, Clock clock) {
        this.attempts = attempts;
        this.blobs = blobs;
        this.props = props;
        this.clock = clock;
    }

    @Scheduled(cron = "${uom.reading.retention-cron:0 15 * * * *}")
    public int purge() {
        Instant now = clock.instant();
        Instant cutoff = now.minus(Duration.ofDays(props.audioRetentionDays()));
        List<ReadingAttempt> old = attempts.audioOlderThan(cutoff, PageRequest.of(0, 500));
        int deleted = 0;
        for (ReadingAttempt a : old) {
            try {
                blobs.delete(a.audioKey);
                a.audioDeletedAt = now;
                attempts.save(a);
                deleted++;
            } catch (RuntimeException e) {
                log.warn("Chưa xóa được âm thanh {}: {}", a.audioKey, e.getMessage());
            }
        }
        if (deleted > 0) log.info("Đã xóa {} bản ghi âm luyện đọc quá {} ngày", deleted, props.audioRetentionDays());
        return deleted;
    }
}
