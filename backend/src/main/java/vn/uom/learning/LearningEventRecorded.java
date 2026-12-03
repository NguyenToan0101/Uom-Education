package vn.uom.learning;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sự kiện phát ra sau khi một kết quả học tập được ghi (đã commit). Rewards, ngân hàng câu hỏi, dashboard… nghe sự kiện này.
 * Listener phải idempotent: Spring Modulith có thể phát lại sự kiện chưa hoàn tất khi khởi động lại.
 *
 * @param newlyMasteredSkillIds kỹ năng vừa chuyển sang "thành thạo" nhờ sự kiện này
 */
public record LearningEventRecorded(
        long eventId,
        UUID studentId,
        UUID schoolId,
        LearningModule module,
        String activityId,
        UUID questionId,
        List<UUID> skillIds,
        Boolean isCorrect,
        BigDecimal score,
        BigDecimal maxScore,
        Instant occurredAt,
        Long supersedesId,
        List<UUID> newlyMasteredSkillIds) {}
