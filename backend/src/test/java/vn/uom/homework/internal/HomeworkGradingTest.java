package vn.uom.homework.internal;

import org.junit.jupiter.api.Test;
import vn.uom.questionbank.Answer;
import vn.uom.questionbank.QuestionBody;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class HomeworkGradingTest {
    final UUID q1 = UUID.randomUUID(), q2 = UUID.randomUUID(), q3 = UUID.randomUUID();
    final List<HomeworkGrading.ItemSpec> items = List.of(
            new HomeworkGrading.ItemSpec(q1, new QuestionBody.SingleChoice("8 + 5 = ?", List.of(),
                    List.of(new QuestionBody.Choice("a", "12", null), new QuestionBody.Choice("b", "13", null)), "b"), new BigDecimal("2")),
            new HomeworkGrading.ItemSpec(q2, new QuestionBody.FillBlank("{{b1}} + {{b2}} = 10", List.of(),
                    Map.of("b1", List.of("4"), "b2", List.of("6")), null), new BigDecimal("2")),
            new HomeworkGrading.ItemSpec(q3, new QuestionBody.ShortAnswer("Kể về mẹ", List.of(), null,
                    List.of(new QuestionBody.RubricItem("Đúng ý", 1, null))), new BigDecimal("1")));

    @Test
    void gradesAutoItemsAndLeavesOpenItemsForTeacher() {
        Map<String, Answer> answers = Map.of(
                q1.toString(), new Answer.SingleChoiceAnswer("b"),
                q2.toString(), new Answer.FillBlankAnswer(Map.of("b1", "4", "b2", "5")),
                q3.toString(), new Answer.TextAnswer("Mẹ em hiền"));
        var results = HomeworkGrading.gradeAll(items, answers);
        assertThat(results.get(q1.toString()).correct()).isTrue();
        assertThat(results.get(q2.toString()).score()).isEqualByComparingTo("1.00");   // 1/2 chỗ trống đúng
        assertThat(results.get(q3.toString()).pendingManual()).isTrue();
        assertThat(HomeworkGrading.totalScore(results)).isEqualByComparingTo("3.00");
        assertThat(HomeworkGrading.maxScore(items)).isEqualByComparingTo("5.00");
        assertThat(HomeworkGrading.needsGrading(results)).isTrue();
    }

    @Test
    void missingAnswersCountAsWrong() {
        var results = HomeworkGrading.gradeAll(items, Map.of());
        assertThat(results.get(q1.toString()).correct()).isFalse();
        assertThat(HomeworkGrading.totalScore(results)).isEqualByComparingTo("0");
    }

    @Test
    void teacherGradeResolvesPendingItem() {
        var results = new java.util.LinkedHashMap<>(HomeworkGrading.gradeAll(items, Map.of()));
        var r = results.get(q3.toString()).withEvent(10).graded(new BigDecimal("0.75"), "Tốt", 11);
        results.put(q3.toString(), r);
        assertThat(r.correct()).isTrue();
        assertThat(r.eventId()).isEqualTo(11);
        assertThat(HomeworkGrading.needsGrading(results)).isFalse();
        assertThat(HomeworkGrading.totalScore(results)).isEqualByComparingTo("0.75");
    }
}
