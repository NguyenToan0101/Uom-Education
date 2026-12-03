package vn.uom.dashboard.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.LearningQueries;
import vn.uom.learning.MasteryLevel;
import vn.uom.learning.SkillProgressView;
import vn.uom.notification.NotificationMessage;
import vn.uom.notification.Notifier;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Tối Chủ nhật (19:00 giờ VN) gửi phụ huynh (đã đồng ý) bản tóm tắt tuần của con: trong ứng dụng + email.
 * Chỉ gửi cho học sinh có học trong tuần; không so sánh với bạn khác.
 */
@Component
class WeeklyReportJob {
    private static final Logger log = LoggerFactory.getLogger(WeeklyReportJob.class);

    private final LearningQueries learning;
    private final StudentDirectory students;
    private final Notifier notifier;
    private final ZoneId zone;
    private final Clock clock;

    WeeklyReportJob(LearningQueries learning, StudentDirectory students, Notifier notifier, ZoneId businessZone, Clock clock) {
        this.learning = learning;
        this.students = students;
        this.notifier = notifier;
        this.zone = businessZone;
        this.clock = clock;
    }

    @Scheduled(cron = "${uom.dashboard.weekly-report-cron:0 0 19 * * SUN}", zone = "Asia/Ho_Chi_Minh")
    public void send() {
        Instant now = clock.instant();
        Instant since = now.atZone(zone).toLocalDate().minusDays(6).atStartOfDay(zone).toInstant();
        List<UUID> active = learning.activeStudentsSince(since);
        int sent = 0;
        for (LearningQueries.StudentActivity a : learning.activity(active, since, zone)) {
            StudentRef s = students.find(a.studentId()).orElse(null);
            if (s == null) continue;
            notifier.notifyParentsOf(s.id(), new NotificationMessage("WEEKLY_REPORT",
                    "Tuần học của " + s.givenName(), body(s.givenName(), a, learning.skillProgress(s.id()), since),
                    "/phu-huynh/hoc-sinh/" + s.id()), true);
            sent++;
        }
        log.info("Đã gửi báo cáo tuần cho phụ huynh của {} học sinh", sent);
    }

    static String body(String name, LearningQueries.StudentActivity a, List<SkillProgressView> skills, Instant since) {
        long newlyMastered = skills.stream().filter(s -> s.mastery() == MasteryLevel.MASTERED && s.lastPracticedAt() != null
                && !s.lastPracticedAt().isBefore(since)).count();
        long review = skills.stream().filter(SkillProgressView::reviewDue).count();
        StringBuilder sb = new StringBuilder();
        sb.append("Tuần này ").append(name).append(" học ").append(a.activeDays()).append(" ngày, làm ")
                .append(a.answered()).append(" câu, đúng ").append(Math.round(a.accuracy() * 100)).append("%");
        if (a.durationMs() >= 60000) sb.append(", khoảng ").append(a.durationMs() / 60000).append(" phút");
        sb.append(".");
        if (newlyMastered > 0) sb.append(" Con đã thành thạo ").append(newlyMastered).append(" kỹ năng.");
        if (review > 0) sb.append(" Có ").append(review).append(" kỹ năng nên ôn lại.");
        sb.append(" Bố mẹ nhớ khen con nhé!");
        return sb.toString();
    }
}
