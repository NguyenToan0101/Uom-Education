package vn.uom.adaptivemath.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import vn.uom.questionbank.CognitiveLevel;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "practice_session")
class PracticeSession extends AssignedIdEntity {
    UUID studentId;
    UUID schoolId;
    UUID skillId;
    int targetCount;
    int answered;
    int correct;
    int correctStreak;
    int wrongStreak;
    UUID currentQuestionId;
    @Enumerated(EnumType.STRING) CognitiveLevel currentLevel;
    /** JSON mảng id câu đã ra. */
    @JdbcTypeCode(SqlTypes.JSON) String served = "[]";
    Instant startedAt;
    Instant lastActivityAt;
    Instant endedAt;
    @Version int version;

    protected PracticeSession() {}

    PracticeSession(UUID studentId, UUID schoolId, UUID skillId, int targetCount, Instant now) {
        this.studentId = studentId;
        this.schoolId = schoolId;
        this.skillId = skillId;
        this.targetCount = targetCount;
        this.startedAt = now;
        this.lastActivityAt = now;
    }

    boolean ended() {
        return endedAt != null;
    }
}

interface PracticeSessionRepository extends JpaRepository<PracticeSession, UUID> {
    @Query("select s from PracticeSession s where s.studentId = ?1 and s.endedAt is null")
    List<PracticeSession> openOf(UUID studentId);
}
