package vn.uom.homework.internal;

import vn.uom.questionbank.Answer;
import vn.uom.questionbank.AnswerGrader;
import vn.uom.questionbank.GradeResult;
import vn.uom.questionbank.QuestionBody;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Chấm cả bài – hàm thuần, không DB. */
final class HomeworkGrading {
    private HomeworkGrading() {}

    record ItemSpec(UUID questionId, QuestionBody body, BigDecimal points) {}

    /**
     * Kết quả một câu trong một lượt làm.
     *
     * @param manual        câu tự luận / trả lời ngắn cần giáo viên chấm
     * @param teacherGraded giáo viên đã chấm (với câu manual)
     * @param eventId       learning_event mới nhất của câu này (để sửa điểm bằng supersedes)
     */
    record ItemResult(Boolean correct, BigDecimal score, BigDecimal maxScore, boolean manual, boolean teacherGraded,
                      Map<String, Boolean> parts, Long eventId, String feedback) {
        ItemResult withEvent(long id) {
            return new ItemResult(correct, score, maxScore, manual, teacherGraded, parts, id, feedback);
        }

        ItemResult graded(BigDecimal teacherScore, String teacherFeedback, long newEventId) {
            boolean ok = teacherScore.multiply(BigDecimal.TWO).compareTo(maxScore) >= 0;
            return new ItemResult(ok, teacherScore.setScale(2, RoundingMode.HALF_UP), maxScore, true, true, parts,
                    newEventId, teacherFeedback);
        }

        boolean pendingManual() {
            return manual && !teacherGraded;
        }
    }

    static Map<String, ItemResult> gradeAll(List<ItemSpec> items, Map<String, Answer> answers) {
        Map<String, ItemResult> out = new LinkedHashMap<>();
        for (ItemSpec it : items) {
            Answer a = answers.get(it.questionId().toString());
            GradeResult g = AnswerGrader.grade(it.body(), a, it.points());
            out.put(it.questionId().toString(), new ItemResult(g.correct(), g.score(), it.points(), g.needsManualGrading(),
                    false, g.partResults(), null, null));
        }
        return out;
    }

    static BigDecimal totalScore(Map<String, ItemResult> results) {
        return results.values().stream().map(r -> r.score() == null ? BigDecimal.ZERO : r.score())
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal maxScore(List<ItemSpec> items) {
        return items.stream().map(ItemSpec::points).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
    }

    static boolean needsGrading(Map<String, ItemResult> results) {
        return results.values().stream().anyMatch(ItemResult::pendingManual);
    }
}
