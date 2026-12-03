package vn.uom.rewards.internal;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import vn.uom.learning.LearningEventRecorded;
import vn.uom.notification.NotificationMessage;
import vn.uom.notification.Notifier;
import vn.uom.rewards.RewardsProperties;

import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Cộng sao, cập nhật chuỗi ngày học, trao huy hiệu từ kết quả học tập chung – dùng chung cho MỌI phân hệ.
 * Idempotent: sổ sao khóa theo (source_event_id, reason), huy hiệu theo (student, badge), chuỗi ngày không đổi
 * khi nhận lại sự kiện cùng ngày → an toàn khi Modulith phát lại sự kiện.
 * Cố ý KHÔNG có bảng xếp hạng giữa học sinh.
 */
@Component
class RewardEngine {
    static final String REASON_CORRECT = "CORRECT_ANSWER";

    private final RewardSummaryRepository summaries;
    private final RewardLedgerRepository ledger;
    private final Notifier notifier;
    private final RewardsProperties props;
    private final ZoneId zone;
    private final Clock clock;

    RewardEngine(RewardSummaryRepository summaries, RewardLedgerRepository ledger, Notifier notifier,
                 RewardsProperties props, ZoneId businessZone, Clock clock) {
        this.summaries = summaries;
        this.ledger = ledger;
        this.notifier = notifier;
        this.props = props;
        this.zone = businessZone;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(LearningEventRecorded e) {
        summaries.ensureExists(e.studentId());
        RewardSummary summary = summaries.findForUpdate(e.studentId()).orElseThrow();
        List<String> earned = new ArrayList<>();

        summary.apply(summary.streak().recordActivity(e.occurredAt().atZone(zone).toLocalDate()));
        int streak = summary.streak().current();
        if (streak >= 3) earned.add("STREAK_3");
        if (streak >= 7) earned.add("STREAK_7");
        if (streak >= 30) earned.add("STREAK_30");

        boolean firstTimeCorrect = Boolean.TRUE.equals(e.isCorrect()) && e.supersedesId() == null;
        if (firstTimeCorrect && props.starsPerCorrect() > 0
                && ledger.addStars(e.studentId(), props.starsPerCorrect(), REASON_CORRECT, e.eventId()) == 1) {
            summary.addStars(props.starsPerCorrect());
            earned.add("FIRST_STEP");
        }
        if (summary.getTotalStars() >= 100) earned.add("STARS_100");
        if (!e.newlyMasteredSkillIds().isEmpty()) earned.add("SKILL_MASTER");

        for (String badge : earned) {
            if (ledger.awardBadge(e.studentId(), badge, clock.instant()) == 1) {
                notifier.notifyStudent(e.studentId(), new NotificationMessage("BADGE_AWARDED",
                        "Con nhận được huy hiệu mới!", "Huy hiệu: " + ledger.badgeName(badge), "/hoc-sinh/phan-thuong"));
            }
        }
    }
}
