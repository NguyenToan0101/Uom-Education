package vn.uom.rewards.internal;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class StreakTest {
    final LocalDate d = LocalDate.of(2026, 12, 1);

    @Test
    void consecutiveDaysGrow() {
        Streak s = new Streak(null, 0, 0).recordActivity(d).recordActivity(d.plusDays(1)).recordActivity(d.plusDays(2));
        assertThat(s.current()).isEqualTo(3);
        assertThat(s.longest()).isEqualTo(3);
    }

    @Test
    void sameDayAndLateEventsAreIgnored() {
        Streak s = new Streak(null, 0, 0).recordActivity(d).recordActivity(d).recordActivity(d.minusDays(3));
        assertThat(s.current()).isEqualTo(1);
    }

    @Test
    void gapResetsButKeepsLongest() {
        Streak s = new Streak(d, 5, 5).recordActivity(d.plusDays(3));
        assertThat(s.current()).isEqualTo(1);
        assertThat(s.longest()).isEqualTo(5);
    }

    @Test
    void displayedStreakBreaksAfterAMissedDay() {
        Streak s = new Streak(d, 4, 4);
        assertThat(s.effectiveCurrent(d.plusDays(1))).isEqualTo(4);   // hôm nay chưa học vẫn giữ chuỗi
        assertThat(s.effectiveCurrent(d.plusDays(2))).isZero();
    }
}
