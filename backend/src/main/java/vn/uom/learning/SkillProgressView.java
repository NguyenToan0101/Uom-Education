package vn.uom.learning;

import java.time.Instant;
import java.util.UUID;

public record SkillProgressView(UUID skillId, String skillCode, String skillDescription, int attempts, int correct,
                                double recentAccuracy, MasteryLevel mastery, boolean reviewDue,
                                Instant lastPracticedAt, Instant nextReviewAt) {}
