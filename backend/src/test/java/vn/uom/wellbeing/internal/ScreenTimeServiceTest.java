package vn.uom.wellbeing.internal;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ScreenTimeServiceTest {
    final Instant t0 = Instant.parse("2026-12-01T01:00:00Z");

    @Test
    void creditsElapsedTimeBetweenHeartbeatsWithCaps() {
        assertThat(ScreenTimeService.creditSeconds(null, t0)).isZero();                    // nhịp đầu tiên
        assertThat(ScreenTimeService.creditSeconds(t0, t0.plusSeconds(60))).isEqualTo(60);
        assertThat(ScreenTimeService.creditSeconds(t0, t0.plusSeconds(100))).isEqualTo(70); // trần cho mỗi nhịp
        assertThat(ScreenTimeService.creditSeconds(t0, t0.plusSeconds(600))).isZero();     // đã rời ứng dụng
        assertThat(ScreenTimeService.creditSeconds(t0, t0.minusSeconds(5))).isZero();
    }

    @Test
    void locksWhenLimitReached() {
        assertThat(ScreenTimeService.summarize(29 * 60, 30).locked()).isFalse();
        assertThat(ScreenTimeService.summarize(30 * 60, 30).locked()).isTrue();
        assertThat(ScreenTimeService.summarize(30 * 60, 30).remainingMinutes()).isZero();
        assertThat(ScreenTimeService.summarize(5000, null).locked()).isFalse();
    }
}
