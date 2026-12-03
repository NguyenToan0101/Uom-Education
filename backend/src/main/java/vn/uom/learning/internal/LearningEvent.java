package vn.uom.learning.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.uom.learning.LearningModule;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "learning_event")
class LearningEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID schoolId;
    private UUID studentId;

    @Enumerated(EnumType.STRING)
    private LearningModule module;

    private String activityId;
    private UUID questionId;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "uuid[]")
    private UUID[] skillIds;

    private Boolean isCorrect;
    private BigDecimal score;
    private BigDecimal maxScore;
    private Integer durationMs;
    private int attemptNo;
    private Long supersedesId;
    private String idempotencyKey;
    private Instant occurredAt;

    @Column(insertable = false, updatable = false)
    private Instant createdAt;

    protected LearningEvent() {}

    LearningEvent(UUID schoolId, UUID studentId, LearningModule module, String activityId, UUID questionId,
                  UUID[] skillIds, Boolean isCorrect, BigDecimal score, BigDecimal maxScore, Integer durationMs,
                  int attemptNo, Long supersedesId, String idempotencyKey, Instant occurredAt) {
        this.schoolId = schoolId;
        this.studentId = studentId;
        this.module = module;
        this.activityId = activityId;
        this.questionId = questionId;
        this.skillIds = skillIds;
        this.isCorrect = isCorrect;
        this.score = score;
        this.maxScore = maxScore;
        this.durationMs = durationMs;
        this.attemptNo = attemptNo;
        this.supersedesId = supersedesId;
        this.idempotencyKey = idempotencyKey;
        this.occurredAt = occurredAt;
    }

    Long getId() { return id; }
    UUID getStudentId() { return studentId; }
    LearningModule getModule() { return module; }
    String getActivityId() { return activityId; }
    UUID getQuestionId() { return questionId; }
    UUID[] getSkillIds() { return skillIds; }
    Boolean getIsCorrect() { return isCorrect; }
    BigDecimal getScore() { return score; }
    BigDecimal getMaxScore() { return maxScore; }
    Integer getDurationMs() { return durationMs; }
    int getAttemptNo() { return attemptNo; }
    Long getSupersedesId() { return supersedesId; }
    Instant getOccurredAt() { return occurredAt; }
}
