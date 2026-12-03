package vn.uom.homework.internal;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "homework")
class Homework extends AssignedIdEntity {
    enum Status { DRAFT, ASSIGNED, CLOSED }

    /** Khi nào học sinh được xem đáp án đúng + lời giải. */
    enum ShowAnswers {
        /** Sau khi nộp lượt cuối cùng (hết lượt làm lại) hoặc khi bài đã hết hạn / đóng. */
        AFTER_SUBMIT,
        /** Chỉ khi bài đã hết hạn / đóng. */
        AFTER_DUE,
        NEVER
    }

    UUID schoolId;
    UUID classId;
    UUID createdBy;
    String title;
    String instructions;
    String subjectCode;
    @Enumerated(EnumType.STRING) Status status = Status.DRAFT;
    Instant dueAt;
    int maxAttempts = 3;
    @Enumerated(EnumType.STRING) ShowAnswers showAnswers = ShowAnswers.AFTER_SUBMIT;
    Instant assignedAt;
    Instant reminderSentAt;
    Instant createdAt;
    Instant updatedAt;
    @Version int version;

    protected Homework() {}

    Homework(UUID schoolId, UUID classId, UUID createdBy, Instant now) {
        this.schoolId = schoolId;
        this.classId = classId;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    boolean pastDue(Instant now) {
        return dueAt != null && now.isAfter(dueAt);
    }
}

@Entity
@Table(name = "homework_item")
@IdClass(HomeworkItem.Key.class)
class HomeworkItem {
    @Id UUID homeworkId;
    @Id int position;
    UUID questionId;
    BigDecimal points;

    protected HomeworkItem() {}

    HomeworkItem(UUID homeworkId, int position, UUID questionId, BigDecimal points) {
        this.homeworkId = homeworkId;
        this.position = position;
        this.questionId = questionId;
        this.points = points;
    }

    record Key(UUID homeworkId, int position) implements Serializable {}
}

@Entity
@Table(name = "homework_attempt")
class HomeworkAttempt extends AssignedIdEntity {
    enum Status { IN_PROGRESS, SUBMITTED }

    UUID homeworkId;
    UUID studentId;
    int attemptNo;
    @Enumerated(EnumType.STRING) Status status = Status.IN_PROGRESS;
    /** JSON {questionId: Answer} */
    @JdbcTypeCode(SqlTypes.JSON) String answers = "{}";
    /** JSON {questionId: ItemResult} */
    @JdbcTypeCode(SqlTypes.JSON) String results;
    BigDecimal score;
    BigDecimal maxScore;
    boolean needsGrading;
    boolean late;
    Integer durationMs;
    Instant startedAt;
    Instant submittedAt;
    @Version int version;

    protected HomeworkAttempt() {}

    HomeworkAttempt(UUID homeworkId, UUID studentId, int attemptNo, Instant now) {
        this.homeworkId = homeworkId;
        this.studentId = studentId;
        this.attemptNo = attemptNo;
        this.startedAt = now;
    }

    boolean submitted() {
        return status == Status.SUBMITTED;
    }
}
