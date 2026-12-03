package vn.uom.learning.internal;

import org.junit.jupiter.api.Test;
import vn.uom.learning.MasteryLevel;
import vn.uom.learning.MasteryState;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultMasteryPolicyTest {
    final DefaultMasteryPolicy policy = new DefaultMasteryPolicy();
    final Instant t0 = Instant.parse("2026-12-01T02:00:00Z");

    MasteryState answer(MasteryState s, Instant at, boolean... results) {
        for (boolean r : results) s = policy.next(s, r, at);
        return s;
    }

    @Test
    void needsFiveAnswersAtEightyPercent() {
        MasteryState s = answer(MasteryState.initial(), t0, true, true, true, true);
        assertThat(s.level()).isEqualTo(MasteryLevel.LEARNING);
        s = answer(s, t0, true);
        assertThat(s.level()).isEqualTo(MasteryLevel.MASTERED);
        assertThat(s.nextReviewAt()).isEqualTo(t0.plus(Duration.ofDays(1)));
    }

    @Test
    void spacedReviewDoublesIntervalWhenCorrect() {
        MasteryState s = answer(MasteryState.initial(), t0, true, true, true, true, true);
        Instant day1 = t0.plus(Duration.ofDays(1));
        s = policy.next(s, true, day1);
        assertThat(s.reviewIntervalDays()).isEqualTo(2);
        assertThat(s.nextReviewAt()).isEqualTo(day1.plus(Duration.ofDays(2)));
        // Trả lời trước hạn ôn không đổi lịch ôn
        MasteryState early = policy.next(s, true, day1.plus(Duration.ofHours(1)));
        assertThat(early.nextReviewAt()).isEqualTo(s.nextReviewAt());
    }

    @Test
    void wrongAtReviewMarksNeedsReview() {
        MasteryState s = answer(MasteryState.initial(), t0, true, true, true, true, true);
        s = policy.next(s, false, t0.plus(Duration.ofDays(1)));
        assertThat(s.level()).isEqualTo(MasteryLevel.NEEDS_REVIEW);
        assertThat(s.reviewDue(t0.plus(Duration.ofDays(1)))).isTrue();
    }

    @Test
    void decliningAccuracyMarksNeedsReviewAndRecovers() {
        MasteryState s = answer(MasteryState.initial(), t0, true, true, true, true, true);
        s = answer(s, t0.plus(Duration.ofHours(1)), false, false, false, false, false);
        assertThat(s.level()).isEqualTo(MasteryLevel.NEEDS_REVIEW);
        s = answer(s, t0.plus(Duration.ofHours(2)), true, true, true, true, true, true, true, true, true, true);
        assertThat(s.level()).isEqualTo(MasteryLevel.MASTERED);
    }

    @Test
    void recentResultsCapped() {
        MasteryState s = MasteryState.initial();
        for (int i = 0; i < 50; i++) s = policy.next(s, i % 2 == 0, t0);
        assertThat(s.recentResults()).hasSize(MasteryState.MAX_RECENT);
        assertThat(s.attempts()).isEqualTo(50);
    }
}
