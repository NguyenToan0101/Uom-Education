package vn.uom.questionbank.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.uom.questionbank.CognitiveLevel;
import vn.uom.questionbank.QuestionBody;
import vn.uom.questionbank.QuestionType;
import vn.uom.questionbank.QuestionView;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "question")
class Question extends AssignedIdEntity {
    enum Status { DRAFT, APPROVED, ARCHIVED }

    enum Source { MANUAL, AI, IMPORT }

    private UUID schoolId;

    @Enumerated(EnumType.STRING)
    private QuestionType type;

    @Enumerated(EnumType.STRING)
    private CognitiveLevel level;

    private UUID lessonId;

    @JdbcTypeCode(SqlTypes.JSON)
    private QuestionBody body;

    private String explanation;

    @Enumerated(EnumType.STRING)
    private Status status = Status.DRAFT;

    @Enumerated(EnumType.STRING)
    private Source source = Source.MANUAL;

    private int usageCount;
    private int observedAttempts;
    private int observedCorrect;
    private UUID createdBy;
    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private int version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "question_skill", joinColumns = @JoinColumn(name = "question_id"))
    @Column(name = "skill_id")
    private Set<UUID> skillIds = new HashSet<>();

    protected Question() {}

    Question(UUID schoolId, QuestionBody body, CognitiveLevel level, UUID lessonId, Set<UUID> skillIds,
             String explanation, Source source, UUID createdBy, Instant now) {
        this.schoolId = schoolId;
        this.source = source;
        this.createdBy = createdBy;
        this.createdAt = now;
        update(body, level, lessonId, skillIds, explanation, now);
    }

    void update(QuestionBody body, CognitiveLevel level, UUID lessonId, Set<UUID> skillIds, String explanation, Instant now) {
        this.body = body;
        this.type = body.questionType();
        this.level = level;
        this.lessonId = lessonId;
        this.skillIds = new HashSet<>(skillIds);
        this.explanation = explanation;
        this.updatedAt = now;
    }

    void approve(Instant now) {
        this.status = Status.APPROVED;
        this.updatedAt = now;
    }

    void archive(Instant now) {
        this.status = Status.ARCHIVED;
        this.updatedAt = now;
    }

    void recordUsage(boolean correct) {
        usageCount++;
        observedAttempts++;
        if (correct) observedCorrect++;
    }

    UUID getSchoolId() { return schoolId; }
    UUID getCreatedBy() { return createdBy; }
    Status getStatus() { return status; }
    QuestionBody getBody() { return body; }

    QuestionView view() {
        return new QuestionView(getId(), type, level, lessonId, Set.copyOf(skillIds), body, explanation, status.name(), schoolId,
                source.name(), observedAttempts, observedCorrect);
    }
}
