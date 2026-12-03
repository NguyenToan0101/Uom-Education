package vn.uom.questionbank;

import java.util.Set;
import java.util.UUID;

/** Bản đầy đủ (có đáp án) – chỉ cho giáo viên và cho các module chấm bài phía server. */
public record QuestionView(UUID id, QuestionType type, CognitiveLevel level, UUID lessonId, Set<UUID> skillIds,
                           QuestionBody body, String explanation, String status, UUID schoolId, String source,
                           int observedAttempts, int observedCorrect) {

    public boolean isApproved() {
        return "APPROVED".equals(status);
    }

    /** Kho chung (schoolId null) hoặc kho của chính trường. */
    public boolean visibleTo(UUID school) {
        return schoolId == null || schoolId.equals(school);
    }
}
