package vn.uom.homework.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import vn.uom.questionbank.Answer;
import vn.uom.questionbank.CognitiveLevel;
import vn.uom.questionbank.QuestionBody;
import vn.uom.questionbank.QuestionType;
import vn.uom.questionbank.QuestionView;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class Dtos {
    private Dtos() {}

    record ItemInput(@NotNull UUID questionId, @DecimalMin("0.25") @DecimalMax("10") BigDecimal points) {}

    record UpsertHomework(@NotNull UUID classId, @NotBlank @Size(max = 200) String title,
                          @Size(max = 4000) String instructions, String subjectCode, Instant dueAt,
                          @Min(1) @Max(10) Integer maxAttempts, Homework.ShowAnswers showAnswers,
                          @NotEmpty @Size(max = 50) List<@Valid ItemInput> items) {}

    record ExtendDue(@NotNull Instant dueAt) {}

    record HomeworkSummary(UUID id, UUID classId, String title, String subjectCode, String status, Instant dueAt,
                           int maxAttempts, String showAnswers, Instant assignedAt, Instant createdAt,
                           int questionCount, int studentCount, int submittedCount, Double averagePercent,
                           int needsGradingCount) {}

    record ItemView(int position, BigDecimal points, QuestionView question) {}

    record StudentRow(UUID studentId, String givenName, String avatar, int attemptsUsed, BigDecimal bestScore,
                      BigDecimal maxScore, Instant lastSubmittedAt, boolean needsGrading, boolean inProgress,
                      UUID latestAttemptId, boolean late) {}

    record HomeworkDetail(HomeworkSummary summary, String instructions, List<ItemView> items, List<StudentRow> students) {}

    record GradeRequest(@NotNull UUID questionId, @NotNull @DecimalMin("0") BigDecimal score,
                        @Size(max = 1000) String feedback) {}

    /** Bản cho giáo viên: có đáp án, bài làm và kết quả từng câu. */
    record AttemptReview(UUID attemptId, UUID homeworkId, UUID studentId, String studentName, int attemptNo,
                         String status, BigDecimal score, BigDecimal maxScore, boolean needsGrading, boolean late,
                         Instant startedAt, Instant submittedAt, Integer durationMs, List<ReviewItem> items) {}

    record ReviewItem(int position, BigDecimal points, QuestionView question, Answer answer,
                      HomeworkGrading.ItemResult result) {}

    // ---- Học sinh ----

    record StudentQuestion(UUID id, QuestionType type, CognitiveLevel level, BigDecimal points, QuestionBody body) {}

    record AttemptSession(UUID attemptId, UUID homeworkId, String title, String instructions, int attemptNo,
                          int maxAttempts, Instant dueAt, List<StudentQuestion> questions, Map<String, Answer> answers) {}

    record SubmitRequest(Map<String, Answer> answers, @Min(0) Integer durationMs) {}

    /**
     * @param solution đề kèm đáp án – chỉ có khi được phép xem đáp án (theo cài đặt của bài)
     */
    record ResultItem(UUID questionId, int position, QuestionType type, BigDecimal points, QuestionBody body,
                      Answer answer, Boolean correct, BigDecimal score, boolean pendingTeacher,
                      Map<String, Boolean> parts, QuestionBody solution, String explanation, String feedback) {}

    record AttemptResult(UUID attemptId, UUID homeworkId, String title, int attemptNo, int maxAttempts,
                         int attemptsLeft, BigDecimal score, BigDecimal maxScore, boolean needsGrading,
                         boolean answersRevealed, Instant submittedAt, List<ResultItem> items) {}
}
