package vn.uom.questionbank;

import org.junit.jupiter.api.Test;
import vn.uom.questionbank.Answer.*;
import vn.uom.questionbank.QuestionBody.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerGraderTest {
    static final BigDecimal TWO = new BigDecimal("2");
    static final List<Choice> ABC = List.of(new Choice("a", "12", null), new Choice("b", "13", null), new Choice("c", "14", null));

    @Test
    void singleChoice() {
        var q = new SingleChoice("8 + 5 = ?", List.of(), ABC, "b");
        assertThat(AnswerGrader.grade(q, new SingleChoiceAnswer("b"), TWO).score()).isEqualByComparingTo("2");
        assertThat(AnswerGrader.grade(q, new SingleChoiceAnswer("a"), TWO).correct()).isFalse();
        // Sai loại câu trả lời → sai, không ném lỗi
        assertThat(AnswerGrader.grade(q, new TextAnswer("13"), TWO).score()).isEqualByComparingTo("0");
    }

    @Test
    void multipleChoiceAllOrNothingByDefault() {
        var q = new MultipleChoice("Chọn số chẵn", List.of(), ABC, Set.of("a", "c"));
        assertThat(AnswerGrader.grade(q, new MultipleChoiceAnswer(Set.of("a", "c")), TWO).correct()).isTrue();
        assertThat(AnswerGrader.grade(q, new MultipleChoiceAnswer(Set.of("a")), TWO).score()).isEqualByComparingTo("0");
    }

    @Test
    void multipleChoicePartialPenalisesWrongPicks() {
        var q = new MultipleChoice("Chọn số chẵn", List.of(), ABC, Set.of("a", "c"));
        assertThat(AnswerGrader.grade(q, new MultipleChoiceAnswer(Set.of("a")), TWO, ScoringMode.PARTIAL).score())
                .isEqualByComparingTo("1");
        // 1 đúng − 1 sai = 0 → 0 điểm (không cho chọn tất cả để "ăn" điểm)
        assertThat(AnswerGrader.grade(q, new MultipleChoiceAnswer(Set.of("a", "b")), TWO, ScoringMode.PARTIAL).score())
                .isEqualByComparingTo("0");
    }

    @Test
    void trueFalsePartialPerStatement() {
        var q = new TrueFalse("Đ/S", List.of(), List.of(new Statement("s1", "7+6=13", true), new Statement("s2", "14-8=7", false)));
        GradeResult r = AnswerGrader.grade(q, new TrueFalseAnswer(Map.of("s1", true, "s2", true)), TWO);
        assertThat(r.score()).isEqualByComparingTo("1");
        assertThat(r.correct()).isFalse();
        assertThat(r.partResults()).containsEntry("s1", true).containsEntry("s2", false);
    }

    @Test
    void matching() {
        var q = new Matching("Nối", List.of(), List.of(new Choice("l1", "2+3", null), new Choice("l2", "4+4", null)),
                List.of(new Choice("r1", "5", null), new Choice("r2", "8", null), new Choice("r3", "9", null)),
                Map.of("l1", "r1", "l2", "r2"));
        assertThat(AnswerGrader.grade(q, new MatchingAnswer(Map.of("l1", "r1", "l2", "r2")), TWO).correct()).isTrue();
        assertThat(AnswerGrader.grade(q, new MatchingAnswer(Map.of("l1", "r1", "l2", "r3")), TWO).score()).isEqualByComparingTo("1");
    }

    @Test
    void ordering() {
        var q = new Ordering("Bé → lớn", List.of(), List.of(new Choice("x", "17", null), new Choice("y", "9", null),
                new Choice("z", "12", null)), List.of("y", "z", "x"));
        assertThat(AnswerGrader.grade(q, new OrderingAnswer(List.of("y", "z", "x")), TWO).correct()).isTrue();
        assertThat(AnswerGrader.grade(q, new OrderingAnswer(List.of("y", "x", "z")), TWO).score()).isEqualByComparingTo("0");
        assertThat(AnswerGrader.grade(q, new OrderingAnswer(List.of("y", "x", "z")), new BigDecimal("3"), ScoringMode.PARTIAL).score())
                .isEqualByComparingTo("1");
    }

    @Test
    void fillBlankNormalisesVietnameseAndNumbers() {
        var q = new FillBlank("Con {{b1}} kêu meo meo. Có {{b2}} quả.", List.of(),
                Map.of("b1", List.of("mèo"), "b2", List.of("1000")), null);
        // "mèo" dạng tổ hợp (NFD), khoảng trắng thừa, hoa thường; số có dấu cách hàng nghìn
        String nfd = java.text.Normalizer.normalize("  Mèo ", java.text.Normalizer.Form.NFD);
        GradeResult r = AnswerGrader.grade(q, new FillBlankAnswer(Map.of("b1", nfd, "b2", "1 000")), TWO);
        assertThat(r.correct()).isTrue();
        assertThat(AnswerGrader.sameText("12,5", "12.50", false)).isTrue();
        assertThat(AnswerGrader.sameText("meo", "mèo", false)).isFalse();   // dấu thanh là khác chữ
    }

    @Test
    void essayNeedsTeacher() {
        var q = new Essay("Viết đoạn văn", List.of(), null, List.of(new RubricItem("Nội dung", 2, null)));
        GradeResult r = AnswerGrader.grade(q, new TextAnswer("..."), TWO);
        assertThat(r.needsManualGrading()).isTrue();
        assertThat(r.score()).isNull();
    }
}
