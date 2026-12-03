package vn.uom.wellbeing.internal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.shared.api.ApiException;
import vn.uom.wellbeing.ScreenTime;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
class ScreenTimeService implements ScreenTime {
    /** Ứng dụng gửi nhịp mỗi 60 giây khi đang mở; cho phép trễ mạng tới 70 giây. */
    static final Duration MAX_CREDIT = Duration.ofSeconds(70);
    /** Khoảng lặng dài hơn mức này = đã rời ứng dụng, nhịp tiếp theo không được cộng giờ. */
    static final Duration IDLE_GAP = Duration.ofSeconds(120);

    private final ScreenTimeLimitRepository limits;
    private final DailyUsageRepository usage;
    private final ZoneId zone;
    private final Clock clock;

    ScreenTimeService(ScreenTimeLimitRepository limits, DailyUsageRepository usage, ZoneId businessZone, Clock clock) {
        this.limits = limits;
        this.usage = usage;
        this.zone = businessZone;
        this.clock = clock;
    }

    /** Số giây được cộng cho một nhịp, tính hoàn toàn phía server. */
    static int creditSeconds(Instant last, Instant now) {
        if (last == null || !now.isAfter(last)) return 0;
        Duration gap = Duration.between(last, now);
        if (gap.compareTo(IDLE_GAP) > 0) return 0;
        return (int) Math.min(gap.getSeconds(), MAX_CREDIT.getSeconds());
    }

    static UsageToday summarize(int seconds, Integer limitMinutes) {
        int used = seconds / 60;
        if (limitMinutes == null) return new UsageToday(used, null, null, false);
        int remaining = Math.max(0, limitMinutes - used);
        return new UsageToday(used, limitMinutes, remaining, remaining == 0);
    }

    UsageToday heartbeat(UUID studentId) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zone).toLocalDate();
        usage.ensureExists(studentId, today);
        DailyUsage u = usage.findForUpdate(studentId, today).orElseThrow();
        u.seconds += creditSeconds(u.lastHeartbeatAt, now);
        u.lastHeartbeatAt = now;
        return summarize(u.seconds, limitOf(studentId));
    }

    @Override
    @Transactional(readOnly = true)
    public UsageToday today(UUID studentId) {
        LocalDate today = clock.instant().atZone(zone).toLocalDate();
        int seconds = usage.findById(new DailyUsage.Key(studentId, today)).map(u -> u.seconds).orElse(0);
        return summarize(seconds, limitOf(studentId));
    }

    @Override
    @Transactional(readOnly = true)
    public void requireTimeLeft(UUID studentId) {
        if (today(studentId).locked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "SCREEN_TIME_EXCEEDED",
                    "Hôm nay con đã học đủ thời gian bố mẹ cho phép rồi. Mai mình học tiếp nhé!");
        }
    }

    void setLimit(UUID studentId, Integer dailyMinutes, UUID parentId) {
        if (dailyMinutes == null) {
            limits.deleteById(studentId);
            return;
        }
        ScreenTimeLimit l = limits.findById(studentId).orElse(null);
        if (l == null) limits.save(new ScreenTimeLimit(studentId, dailyMinutes, parentId, clock.instant()));
        else {
            l.dailyMinutes = dailyMinutes;
            l.setBy = parentId;
            l.updatedAt = clock.instant();
        }
    }

    record DayUsage(LocalDate date, int minutes) {}

    @Transactional(readOnly = true)
    List<DayUsage> lastDays(UUID studentId, int days) {
        LocalDate from = clock.instant().atZone(zone).toLocalDate().minusDays(days - 1L);
        return usage.findByStudentIdAndUsageDateGreaterThanEqualOrderByUsageDate(studentId, from).stream()
                .map(u -> new DayUsage(u.usageDate, u.seconds / 60)).toList();
    }

    @Transactional(readOnly = true)
    Integer limitOf(UUID studentId) {
        return limits.findById(studentId).map(l -> l.dailyMinutes).orElse(null);
    }
}
