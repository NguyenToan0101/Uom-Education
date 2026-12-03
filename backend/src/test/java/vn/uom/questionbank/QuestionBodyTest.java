package vn.uom.questionbank;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import vn.uom.questionbank.QuestionBody.*;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class QuestionBodyTest {
    final ObjectMapper json = new ObjectMapper();

    @Test
    void studentViewNeverContainsAnswers() throws Exception {
        var sc = new SingleChoice("?", List.of(), List.of(new Choice("a", "1", null), new Choice("b", "2", null)), "b");
        assertThat(json.writeValueAsString(sc.forStudent(new Random(1)))).doesNotContain("correctOptionId");

        var fb = new FillBlank("9 + {{b1}} = 15", List.of(), Map.of("b1", List.of("6")), null);
        assertThat(json.writeValueAsString(fb.forStudent(new Random(1)))).doesNotContain("\"6\"");

        var tf = new TrueFalse("?", List.of(), List.of(new Statement("s1", "x", true)));
        assertThat(json.writeValueAsString(tf.forStudent(new Random(1)))).doesNotContain("true");
    }

    @Test
    void orderingIsShuffledAwayFromCorrectOrder() {
        var o = new Ordering("?", List.of(), List.of(new Choice("x", "1", null), new Choice("y", "2", null)), List.of("x", "y"));
        for (int seed = 0; seed < 20; seed++) {
            var shown = (Ordering) o.forStudent(new Random(seed));
            assertThat(shown.items().stream().map(Choice::id).toList()).isEqualTo(List.of("y", "x"));
            assertThat(shown.correctOrder()).isNull();
        }
    }

    @Test
    void polymorphicJsonRoundTrip() throws Exception {
        QuestionBody q = new Matching("Nối", List.of(), List.of(new Choice("l", "A", null), new Choice("m", "B", null)),
                List.of(new Choice("r", "1", null), new Choice("s", "2", null)), Map.of("l", "r", "m", "s"));
        String s = json.writeValueAsString(q);
        assertThat(s).contains("\"type\":\"MATCHING\"");
        assertThat(json.readValue(s, QuestionBody.class)).isEqualTo(q);
    }

    @Test
    void validationCatchesTeacherMistakes() {
        assertThat(new SingleChoice("?", List.of(), List.of(new Choice("a", "1", null), new Choice("b", "1", null)), "c").validate())
                .contains("Có hai phương án giống nhau", "Đáp án đúng phải là một trong các phương án");
        assertThat(new FillBlank("không có chỗ trống", List.of(), Map.of(), null).validate()).isNotEmpty();
        assertThat(new Matching("?", List.of(), List.of(new Choice("l", "A", null), new Choice("m", "B", null)),
                List.of(new Choice("r", "1", null), new Choice("s", "2", null)), Map.of("l", "r", "m", "r")).validate())
                .contains("Hai ô cột trái không được nối cùng một ô");
    }
}
