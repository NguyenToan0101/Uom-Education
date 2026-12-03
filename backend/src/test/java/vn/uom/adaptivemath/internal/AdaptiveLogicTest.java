package vn.uom.adaptivemath.internal;

import org.junit.jupiter.api.Test;
import vn.uom.learning.MasteryLevel;
import vn.uom.learning.MasteryState;
import vn.uom.questionbank.CognitiveLevel;
import vn.uom.questionbank.QuestionBody;
import vn.uom.questionbank.QuestionType;
import vn.uom.questionbank.QuestionView;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class AdaptiveLogicTest {
    final DefaultDifficultySelector selector = new DefaultDifficultySelector();

    static MasteryState state(MasteryLevel level, String recent) {
        return new MasteryState(recent.length(), (int) recent.chars().filter(c -> c == '1').count(), recent, level, 0, null);
    }

    @Test
    void startsEasyForNewOrStrugglingStudents() {
        assertThat(selector.next(MasteryState.initial(), null, 0, 0)).isEqualTo(CognitiveLevel.M1);
        assertThat(selector.next(state(MasteryLevel.LEARNING, "0010100"), null, 0, 0)).isEqualTo(CognitiveLevel.M1);
        assertThat(selector.next(state(MasteryLevel.NEEDS_REVIEW, "1111110"), null, 0, 0)).isEqualTo(CognitiveLevel.M1);
    }

    @Test
    void startsMediumForStrongStudents() {
        assertThat(selector.next(state(MasteryLevel.LEARNING, "1110111"), null, 0, 0)).isEqualTo(CognitiveLevel.M2);
        assertThat(selector.next(state(MasteryLevel.MASTERED, "11111111"), null, 0, 0)).isEqualTo(CognitiveLevel.M2);
    }

    @Test
    void movesUpAfterTwoCorrectAndDownAfterOneWrong() {
        MasteryState m = state(MasteryLevel.LEARNING, "1101");
        assertThat(selector.next(m, CognitiveLevel.M1, 1, 0)).isEqualTo(CognitiveLevel.M1);
        assertThat(selector.next(m, CognitiveLevel.M1, 2, 0)).isEqualTo(CognitiveLevel.M2);
        assertThat(selector.next(m, CognitiveLevel.M3, 5, 0)).isEqualTo(CognitiveLevel.M3);
        assertThat(selector.next(m, CognitiveLevel.M2, 0, 1)).isEqualTo(CognitiveLevel.M1);
        assertThat(selector.next(m, CognitiveLevel.M1, 0, 3)).isEqualTo(CognitiveLevel.M1);
    }

    static QuestionView q(CognitiveLevel level) {
        QuestionBody body = new QuestionBody.FillBlank("1 + 1 = {{b1}}", List.of(), Map.of("b1", List.of("2")), null);
        return new QuestionView(UUID.randomUUID(), QuestionType.FILL_BLANK, level, null, Set.of(), body, null, "APPROVED",
                null, "MANUAL", 0, 0);
    }

    @Test
    void picksClosestLevelAndAvoidsRepeats() {
        QuestionView m1 = q(CognitiveLevel.M1), m2a = q(CognitiveLevel.M2), m2b = q(CognitiveLevel.M2), m3 = q(CognitiveLevel.M3);
        List<QuestionView> pool = List.of(m1, m2a, m2b, m3);
        Random rnd = new Random(1);
        assertThat(QuestionPicker.pick(pool, CognitiveLevel.M2, List.of(m2a.id()), rnd)).contains(m2b);
        // M2 đã ra hết → lấy mức gần nhất (M1 hoặc M3)
        assertThat(QuestionPicker.pick(pool, CognitiveLevel.M2, List.of(m2a.id(), m2b.id()), rnd).get().level())
                .isIn(CognitiveLevel.M1, CognitiveLevel.M3);
    }

    @Test
    void allowsRepeatsWhenPoolExhaustedButNotTheLastFew() {
        QuestionView a = q(CognitiveLevel.M1), b = q(CognitiveLevel.M1), c = q(CognitiveLevel.M1), d = q(CognitiveLevel.M1);
        List<UUID> served = List.of(a.id(), b.id(), c.id(), d.id());
        QuestionView picked = QuestionPicker.pick(List.of(a, b, c, d), CognitiveLevel.M1, served, new Random(3)).orElseThrow();
        assertThat(picked).isEqualTo(a);   // b, c, d vừa ra → không lặp lại
        assertThat(QuestionPicker.pick(List.of(), CognitiveLevel.M1, List.of(), new Random())).isEmpty();
    }
}
