package vn.uom.rewards.internal;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "student_reward_summary")
class RewardSummary {
    @Id private UUID studentId;
    private int totalStars;
    private int currentStreak;
    private int longestStreak;
    private LocalDate lastActiveDate;

    @Version
    private int version;

    protected RewardSummary() {}

    int getTotalStars() { return totalStars; }

    Streak streak() { return new Streak(lastActiveDate, currentStreak, longestStreak); }

    void apply(Streak s) {
        this.lastActiveDate = s.lastActiveDate();
        this.currentStreak = s.current();
        this.longestStreak = s.longest();
    }

    void addStars(int n) { this.totalStars += n; }
}
