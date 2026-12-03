package vn.uom.learning.internal;

import jakarta.persistence.*;
import vn.uom.learning.MasteryLevel;
import vn.uom.learning.MasteryState;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "skill_progress")
@IdClass(SkillProgress.Key.class)
class SkillProgress {
    @Id private UUID studentId;
    @Id private UUID skillId;
    private int attempts;
    private int correct;
    private String recentResults = "";

    @Enumerated(EnumType.STRING)
    private MasteryLevel mastery = MasteryLevel.NOT_STARTED;

    private int reviewIntervalDays;
    private Instant lastPracticedAt;
    private Instant nextReviewAt;

    @Version
    private int version;

    protected SkillProgress() {}

    UUID getSkillId() { return skillId; }
    UUID getStudentId() { return studentId; }
    Instant getLastPracticedAt() { return lastPracticedAt; }

    MasteryState state() {
        return new MasteryState(attempts, correct, recentResults, mastery, reviewIntervalDays, nextReviewAt);
    }

    void apply(MasteryState s, Instant at) {
        this.attempts = s.attempts();
        this.correct = s.correct();
        this.recentResults = s.recentResults();
        this.mastery = s.level();
        this.reviewIntervalDays = s.reviewIntervalDays();
        this.nextReviewAt = s.nextReviewAt();
        this.lastPracticedAt = at;
    }

    record Key(UUID studentId, UUID skillId) implements Serializable {
        Key() { this(null, null); }
    }
}
