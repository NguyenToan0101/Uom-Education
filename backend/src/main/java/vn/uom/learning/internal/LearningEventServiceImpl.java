package vn.uom.learning.internal;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.content.ContentCatalog;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.*;
import vn.uom.shared.api.ApiException;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class LearningEventServiceImpl implements LearningEventService {
    private final LearningEventRepository events;
    private final SkillProgressRepository progress;
    private final StudentDirectory students;
    private final ContentCatalog content;
    private final MasteryPolicy masteryPolicy;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    LearningEventServiceImpl(LearningEventRepository events, SkillProgressRepository progress, StudentDirectory students,
                             ContentCatalog content, MasteryPolicy masteryPolicy, ApplicationEventPublisher publisher,
                             Clock clock) {
        this.events = events;
        this.progress = progress;
        this.students = students;
        this.content = content;
        this.masteryPolicy = masteryPolicy;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public long record(RecordLearningEvent cmd) {
        validateShape(cmd);
        if (cmd.idempotencyKey() != null) {
            Optional<LearningEvent> existing = events.findByIdempotencyKey(cmd.idempotencyKey());
            if (existing.isPresent()) return existing.get().getId();
        }
        StudentRef student = students.find(cmd.studentId())
                .orElseThrow(() -> ApiException.badRequest("UNKNOWN_STUDENT", "Học sinh không tồn tại"));
        List<UUID> skillIds = List.copyOf(new LinkedHashSet<>(cmd.skillIds()));
        var missing = content.missingSkills(skillIds);
        if (!missing.isEmpty()) {
            throw ApiException.badRequest("UNKNOWN_SKILL", "Kỹ năng không tồn tại: " + missing);
        }
        boolean firstGradeOfPending = false;
        if (cmd.supersedesId() != null) {
            LearningEvent old = events.findById(cmd.supersedesId())
                    .filter(e -> e.getStudentId().equals(cmd.studentId()))
                    .orElseThrow(() -> ApiException.badRequest("UNKNOWN_SUPERSEDED", "Không tìm thấy kết quả cần sửa"));
            if (old.getModule() != cmd.module()) {
                throw ApiException.badRequest("UNKNOWN_SUPERSEDED", "Kết quả cần sửa thuộc phân hệ khác");
            }
            // Bản cũ chưa chấm đúng/sai (tự luận chờ GV) → lần chốt điểm đầu tiên được tính như một lần luyện tập.
            firstGradeOfPending = old.getIsCorrect() == null;
        }

        Instant occurredAt = cmd.occurredAt() != null ? cmd.occurredAt() : clock.instant();
        LearningEvent saved = events.save(new LearningEvent(student.schoolId(), student.id(), cmd.module(), cmd.activityId(),
                cmd.questionId(), skillIds.toArray(UUID[]::new), cmd.isCorrect(), cmd.score(), cmd.maxScore(),
                cmd.durationMs(), cmd.attemptNo(), cmd.supersedesId(), cmd.idempotencyKey(), occurredAt));

        // Sửa điểm (supersedes) không tính là một lần luyện tập mới cho tiến độ kỹ năng – trừ lần chốt điểm đầu tiên.
        List<UUID> newlyMastered = new ArrayList<>();
        if (cmd.isCorrect() != null && (cmd.supersedesId() == null || firstGradeOfPending)) {
            for (UUID skillId : skillIds) {
                progress.ensureExists(student.id(), skillId);
                SkillProgress p = progress.findForUpdate(student.id(), skillId).orElseThrow();
                MasteryState before = p.state();
                MasteryState after = masteryPolicy.next(before, cmd.isCorrect(), occurredAt);
                p.apply(after, occurredAt);
                if (after.level() == MasteryLevel.MASTERED && before.level() != MasteryLevel.MASTERED
                        && before.level() != MasteryLevel.NEEDS_REVIEW) {
                    newlyMastered.add(skillId);
                }
            }
        }

        publisher.publishEvent(new LearningEventRecorded(saved.getId(), student.id(), student.schoolId(), cmd.module(),
                cmd.activityId(), cmd.questionId(), skillIds, cmd.isCorrect(), cmd.score(), cmd.maxScore(), occurredAt,
                cmd.supersedesId(), List.copyOf(newlyMastered)));
        return saved.getId();
    }

    static void validateShape(RecordLearningEvent cmd) {
        if (cmd.studentId() == null || cmd.module() == null) bad("Thiếu học sinh hoặc phân hệ");
        if (cmd.activityId() == null || cmd.activityId().isBlank() || cmd.activityId().length() > 64) bad("activityId không hợp lệ");
        if (cmd.skillIds() == null || cmd.skillIds().isEmpty()) bad("Mỗi kết quả phải gắn với ít nhất một kỹ năng");
        if (cmd.attemptNo() < 1) bad("attemptNo phải ≥ 1");
        if (cmd.durationMs() != null && cmd.durationMs() < 0) bad("durationMs không được âm");
        if (cmd.idempotencyKey() != null && cmd.idempotencyKey().length() > 100) bad("idempotencyKey quá dài");
        if (cmd.score() != null) {
            if (cmd.maxScore() == null || cmd.maxScore().signum() <= 0) bad("Cần maxScore > 0 khi có score");
            if (cmd.score().signum() < 0 || cmd.score().compareTo(cmd.maxScore()) > 0) bad("score phải trong [0, maxScore]");
        }
    }

    private static void bad(String msg) {
        throw ApiException.badRequest("INVALID_LEARNING_EVENT", msg);
    }
}
