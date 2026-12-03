package vn.uom.learning;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Lệnh ghi một kết quả học tập (thường là một câu trả lời).
 *
 * @param activityId     id hoạt động trong phân hệ (bài tập, phiên luyện, lượt thi…)
 * @param isCorrect      null nếu chưa chấm đúng/sai (vd tự luận chờ giáo viên)
 * @param idempotencyKey khuyến nghị: "{module}:{attemptId}:{questionId}" – gửi lại không tạo bản ghi trùng
 * @param supersedesId   id sự kiện bị thay thế khi sửa điểm (vd giáo viên chốt điểm tự luận)
 */
public record RecordLearningEvent(
        UUID studentId,
        LearningModule module,
        String activityId,
        UUID questionId,
        List<UUID> skillIds,
        Boolean isCorrect,
        BigDecimal score,
        BigDecimal maxScore,
        Integer durationMs,
        int attemptNo,
        Instant occurredAt,
        String idempotencyKey,
        Long supersedesId) {

    /** Dạng ngắn cho trường hợp phổ biến: một câu trả lời đã chấm tự động. */
    public static RecordLearningEvent answer(UUID studentId, LearningModule module, String activityId, UUID questionId,
                                             List<UUID> skillIds, boolean correct, BigDecimal score, BigDecimal maxScore,
                                             Integer durationMs, int attemptNo, Instant occurredAt, String idempotencyKey) {
        return new RecordLearningEvent(studentId, module, activityId, questionId, skillIds, correct, score, maxScore,
                durationMs, attemptNo, occurredAt, idempotencyKey, null);
    }
}
