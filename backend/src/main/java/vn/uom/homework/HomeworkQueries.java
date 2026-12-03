package vn.uom.homework;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Truy vấn đọc của phân hệ Bài tập về nhà cho dashboard. Gọi sau khi đã kiểm tra quyền. */
public interface HomeworkQueries {

    /**
     * @param state TODO | IN_PROGRESS | DONE | OVERDUE | CLOSED
     */
    record StudentHomework(UUID homeworkId, String title, String subjectCode, Instant dueAt, String state,
                           int attemptsUsed, int maxAttempts, BigDecimal bestScore, BigDecimal maxScore,
                           boolean needsGrading, int questionCount) {}

    record ClassHomeworkStats(UUID homeworkId, String title, String status, Instant dueAt, int studentCount,
                              int submittedCount, Double averagePercent, int needsGradingCount, int questionCount) {}

    /** Bài đã giao cho lớp của học sinh (mới nhất trước). */
    List<StudentHomework> forStudent(UUID studentId);

    List<ClassHomeworkStats> forClass(UUID classId);
}
