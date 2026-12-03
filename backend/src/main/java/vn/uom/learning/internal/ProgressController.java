package vn.uom.learning.internal;

import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.uom.identity.AccessPolicy;
import vn.uom.learning.LearningModule;
import vn.uom.learning.LearningQueries;
import vn.uom.learning.SkillProgressView;
import vn.uom.shared.security.CurrentUser;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Tiến độ học tập của một học sinh – cho chính học sinh, phụ huynh (đã đồng ý), giáo viên lớp. */
@RestController
@RequestMapping("/api/students/{studentId}")
class ProgressController {
    private final AccessPolicy access;
    private final LearningQueries queries;
    private final LearningEventRepository events;
    private final Clock clock;

    ProgressController(AccessPolicy access, LearningQueries queries, LearningEventRepository events, Clock clock) {
        this.access = access;
        this.queries = queries;
        this.events = events;
        this.clock = clock;
    }

    record EventView(long id, LearningModule module, String activityId, UUID questionId, List<UUID> skillIds,
                     Boolean isCorrect, BigDecimal score, BigDecimal maxScore, Integer durationMs, int attemptNo,
                     Long supersedesId, Instant occurredAt) {}

    @GetMapping("/skill-progress")
    List<SkillProgressView> skillProgress(@PathVariable UUID studentId) {
        access.requireCanViewStudent(CurrentUser.get(), studentId);
        return queries.skillProgress(studentId);
    }

    @GetMapping("/learning-events")
    @Transactional(readOnly = true)
    List<EventView> recentEvents(@PathVariable UUID studentId, @RequestParam(defaultValue = "7") int days) {
        access.requireCanViewStudent(CurrentUser.get(), studentId);
        Instant since = clock.instant().minus(Duration.ofDays(Math.min(Math.max(days, 1), 90)));
        return events.recent(studentId, since, PageRequest.of(0, 500)).stream()
                .map(e -> new EventView(e.getId(), e.getModule(), e.getActivityId(), e.getQuestionId(),
                        Arrays.asList(e.getSkillIds()), e.getIsCorrect(), e.getScore(), e.getMaxScore(),
                        e.getDurationMs(), e.getAttemptNo(), e.getSupersedesId(), e.getOccurredAt()))
                .toList();
    }
}
