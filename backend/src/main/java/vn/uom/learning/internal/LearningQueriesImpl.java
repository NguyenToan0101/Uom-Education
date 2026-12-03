package vn.uom.learning.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.content.ContentCatalog;
import vn.uom.content.SkillRef;
import vn.uom.learning.LearningQueries;
import vn.uom.learning.MasteryState;
import vn.uom.learning.SkillProgressView;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class LearningQueriesImpl implements LearningQueries {
    private final SkillProgressRepository progress;
    private final ContentCatalog content;
    private final Clock clock;
    private final LearningEventRepository events;

    LearningQueriesImpl(SkillProgressRepository progress, ContentCatalog content, Clock clock, LearningEventRepository events) {
        this.events = events;
        this.progress = progress;
        this.content = content;
        this.clock = clock;
    }

    @Override
    public List<SkillProgressView> skillProgress(UUID studentId) {
        List<SkillProgress> rows = progress.findByStudentId(studentId);
        Map<UUID, SkillRef> skills = content.skills(rows.stream().map(SkillProgress::getSkillId).toList()).stream()
                .collect(Collectors.toMap(SkillRef::id, Function.identity()));
        Instant now = clock.instant();
        return rows.stream().map(p -> {
            MasteryState s = p.state();
            SkillRef ref = skills.get(p.getSkillId());
            return new SkillProgressView(p.getSkillId(), ref == null ? null : ref.code(), ref == null ? null : ref.description(),
                    s.attempts(), s.correct(), recentAccuracy(s.recentResults()), s.level(), s.reviewDue(now),
                    p.getLastPracticedAt(), s.nextReviewAt());
        }).sorted(Comparator.comparing(v -> v.skillCode() == null ? "" : v.skillCode())).toList();
    }

    @Override
    public MasteryState masteryOf(UUID studentId, UUID skillId) {
        return progress.findById(new SkillProgress.Key(studentId, skillId)).map(SkillProgress::state)
                .orElse(MasteryState.initial());
    }

    @Override
    public List<StudentActivity> activity(java.util.Collection<UUID> studentIds, Instant since, java.time.ZoneId zone) {
        if (studentIds.isEmpty()) return List.of();
        return events.activity(studentIds, since, zone.getId()).stream().map(r -> new StudentActivity(
                (UUID) r[0], num(r[1]), num(r[2]), num(r[3]), (int) num(r[4]), toInstant(r[5]))).toList();
    }

    @Override
    public List<DailyActivity> daily(UUID studentId, Instant since, java.time.ZoneId zone) {
        return events.daily(studentId, since, zone.getId()).stream().map(r -> new DailyActivity(
                toDate(r[0]), num(r[1]), num(r[2]), num(r[3]))).toList();
    }

    @Override
    public List<SkillCell> skillMatrix(java.util.Collection<UUID> studentIds) {
        if (studentIds.isEmpty()) return List.of();
        Instant now = clock.instant();
        return progress.findByStudentIdIn(studentIds).stream().map(p -> {
            MasteryState s = p.state();
            return new SkillCell(p.getStudentId(), p.getSkillId(), s.level(), recentAccuracy(s.recentResults()),
                    s.attempts(), s.reviewDue(now));
        }).toList();
    }

    @Override
    public List<UUID> activeStudentsSince(Instant since) {
        return events.activeStudentsSince(since);
    }

    private static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    private static Instant toInstant(Object v) {
        if (v instanceof Instant i) return i;
        if (v instanceof java.sql.Timestamp t) return t.toInstant();
        if (v instanceof java.time.OffsetDateTime o) return o.toInstant();
        return null;
    }

    private static java.time.LocalDate toDate(Object v) {
        if (v instanceof java.time.LocalDate d) return d;
        if (v instanceof java.sql.Date d) return d.toLocalDate();
        return java.time.LocalDate.parse(v.toString());
    }

    static double recentAccuracy(String recent) {
        if (recent == null || recent.isEmpty()) return 0;
        String w = recent.length() > DefaultMasteryPolicy.WINDOW ? recent.substring(recent.length() - DefaultMasteryPolicy.WINDOW) : recent;
        return Math.round(1000.0 * w.chars().filter(c -> c == '1').count() / w.length()) / 1000.0;
    }
}
