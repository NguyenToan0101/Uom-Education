package vn.uom.reading.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "reading_passage")
class ReadingPassage extends AssignedIdEntity {
    UUID schoolId;
    int gradeLevel;
    String title;
    String body;
    UUID skillId;
    String status = "ACTIVE";
    UUID createdBy;
    Instant createdAt;

    protected ReadingPassage() {}

    ReadingPassage(UUID schoolId, int gradeLevel, String title, String body, UUID skillId, UUID createdBy, Instant now) {
        this.schoolId = schoolId;
        this.gradeLevel = gradeLevel;
        this.title = title;
        this.body = body;
        this.skillId = skillId;
        this.createdBy = createdBy;
        this.createdAt = now;
    }
}

@Entity
@Table(name = "reading_attempt")
class ReadingAttempt extends AssignedIdEntity {
    UUID passageId;
    UUID studentId;
    UUID schoolId;
    String audioKey;
    String audioContentType;
    Instant audioDeletedAt;
    Integer durationMs;
    String status = "PENDING";
    @JdbcTypeCode(SqlTypes.JSON) String result;
    BigDecimal accuracy;
    BigDecimal wordsPerMinute;
    Integer stars;
    Instant createdAt;
    Instant assessedAt;

    protected ReadingAttempt() {}

    ReadingAttempt(UUID passageId, UUID studentId, UUID schoolId, Integer durationMs, Instant now) {
        this.passageId = passageId;
        this.studentId = studentId;
        this.schoolId = schoolId;
        this.durationMs = durationMs;
        this.createdAt = now;
    }

    boolean hasAudio() {
        return audioKey != null && audioDeletedAt == null;
    }
}

interface ReadingPassageRepository extends JpaRepository<ReadingPassage, UUID> {
    @Query("select p from ReadingPassage p where p.status = 'ACTIVE' and p.gradeLevel = ?1 and (p.schoolId is null or p.schoolId = ?2) order by p.createdAt")
    List<ReadingPassage> forGrade(int grade, UUID schoolId);

    @Query("select p from ReadingPassage p where p.status = 'ACTIVE' and (p.schoolId is null or p.schoolId = ?1) order by p.gradeLevel, p.createdAt")
    List<ReadingPassage> forSchool(UUID schoolId);
}

interface ReadingAttemptRepository extends JpaRepository<ReadingAttempt, UUID> {
    List<ReadingAttempt> findByStudentIdOrderByCreatedAtDesc(UUID studentId, Pageable page);

    @Query("select a from ReadingAttempt a where a.studentId in ?1 and a.createdAt >= ?2 order by a.createdAt desc")
    List<ReadingAttempt> recentOf(Collection<UUID> studentIds, Instant since);

    @Query("select a from ReadingAttempt a where a.audioKey is not null and a.audioDeletedAt is null and a.createdAt < ?1")
    List<ReadingAttempt> audioOlderThan(Instant cutoff, Pageable page);
}
