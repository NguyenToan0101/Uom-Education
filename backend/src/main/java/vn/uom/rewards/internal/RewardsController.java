package vn.uom.rewards.internal;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.uom.identity.AccessPolicy;
import vn.uom.shared.security.CurrentUser;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@RestController
class RewardsController {
    private final AccessPolicy access;
    private final RewardSummaryRepository summaries;
    private final RewardLedgerRepository ledger;
    private final ZoneId zone;
    private final Clock clock;

    RewardsController(AccessPolicy access, RewardSummaryRepository summaries, RewardLedgerRepository ledger,
                      ZoneId businessZone, Clock clock) {
        this.access = access;
        this.summaries = summaries;
        this.ledger = ledger;
        this.zone = businessZone;
        this.clock = clock;
    }

    record BadgeView(String code, String name, String description, String icon, Instant awardedAt) {}

    record RewardsView(int totalStars, int currentStreak, int longestStreak, List<BadgeView> badges) {}

    @GetMapping("/api/students/{studentId}/rewards")
    @Transactional(readOnly = true)
    RewardsView rewards(@PathVariable UUID studentId) {
        access.requireCanViewStudent(CurrentUser.get(), studentId);
        LocalDate today = clock.instant().atZone(zone).toLocalDate();
        List<BadgeView> badges = ledger.badgesOf(studentId).stream()
                .map(r -> new BadgeView((String) r[0], (String) r[1], (String) r[2], (String) r[3], toInstant(r[4])))
                .toList();
        return summaries.findById(studentId)
                .map(s -> new RewardsView(s.getTotalStars(), s.streak().effectiveCurrent(today), s.streak().longest(), badges))
                .orElse(new RewardsView(0, 0, 0, badges));
    }

    private static Instant toInstant(Object v) {
        if (v instanceof Instant i) return i;
        if (v instanceof Timestamp t) return t.toInstant();
        if (v instanceof java.time.OffsetDateTime o) return o.toInstant();
        return null;
    }
}
