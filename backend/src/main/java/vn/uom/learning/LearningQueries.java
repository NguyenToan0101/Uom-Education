package vn.uom.learning;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Truy vấn đọc cho dashboard / Toán thích ứng. Gọi sau khi đã kiểm tra quyền (AccessPolicy). */
public interface LearningQueries {

    List<SkillProgressView> skillProgress(UUID studentId);

    MasteryState masteryOf(UUID studentId, UUID skillId);

    /** Tổng hợp hoạt động của nhiều học sinh từ {@code since}; học sinh chưa học gì không có dòng. */
    List<StudentActivity> activity(Collection<UUID> studentIds, Instant since, ZoneId zone);

    /** Theo ngày (giờ nghiệp vụ) của một học sinh. */
    List<DailyActivity> daily(UUID studentId, Instant since, ZoneId zone);

    /** Ma trận học sinh × kỹ năng (chỉ ô đã có dữ liệu). */
    List<SkillCell> skillMatrix(Collection<UUID> studentIds);

    /** Học sinh có ít nhất một kết quả học tập từ {@code since}. */
    List<UUID> activeStudentsSince(Instant since);

    /**
     * @param answered  số câu đã chấm đúng/sai (không tính bản sửa điểm)
     * @param durationMs tổng thời gian làm bài được ghi nhận
     */
    record StudentActivity(UUID studentId, long answered, long correct, long durationMs, int activeDays,
                           Instant lastActiveAt) {
        public double accuracy() { return answered == 0 ? 0 : Math.round(1000.0 * correct / answered) / 1000.0; }
    }

    record DailyActivity(LocalDate date, long answered, long correct, long durationMs) {}

    record SkillCell(UUID studentId, UUID skillId, MasteryLevel mastery, double recentAccuracy, int attempts,
                     boolean reviewDue) {}
}
