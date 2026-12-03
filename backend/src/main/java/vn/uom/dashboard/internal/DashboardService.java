package vn.uom.dashboard.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.content.ContentCatalog;
import vn.uom.content.SkillRef;
import vn.uom.homework.HomeworkQueries;
import vn.uom.identity.AccessPolicy;
import vn.uom.identity.ClassRef;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.LearningQueries;
import vn.uom.learning.MasteryLevel;
import vn.uom.learning.SkillProgressView;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;

import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Báo cáo tổng hợp từ learning_event (nguồn sự thật duy nhất) + trạng thái bài tập. */
@Service
@Transactional(readOnly = true)
class DashboardService {
    /** Không học ≥ N ngày → gắn cờ "cần quan tâm". */
    static final int INACTIVE_DAYS = 3;
    /** Tỉ lệ đúng dưới mức này (khi đã làm ≥ 10 câu) → gắn cờ. */
    static final double LOW_ACCURACY = 0.6;

    record StudentOverview(UUID studentId, String givenName, String avatar, long answered, double accuracy,
                           long minutes, int activeDays, Instant lastActiveAt, int masteredSkills, int reviewDueSkills,
                           List<String> flags) {}

    record Cell(UUID studentId, UUID skillId, MasteryLevel mastery, double accuracy, int attempts, boolean reviewDue) {}

    record SkillSummary(UUID skillId, String code, String description, String subjectCode, int studentsPracticed,
                        int studentsMastered, double averageAccuracy) {}

    record ClassDashboard(UUID classId, String className, int gradeLevel, int days, int studentCount,
                          long totalAnswered, double accuracy, int activeStudents, List<StudentOverview> students,
                          List<SkillSummary> skills, List<Cell> matrix,
                          List<HomeworkQueries.ClassHomeworkStats> homework) {}

    record Summary(long answered, long correct, double accuracy, long minutes, int activeDays) {}

    record StudentDashboard(UUID studentId, String givenName, String avatar, String className, int gradeLevel, int days,
                            Summary summary, List<LearningQueries.DailyActivity> daily, List<SkillProgressView> skills,
                            List<HomeworkQueries.StudentHomework> homework) {}

    private final StudentDirectory students;
    private final AccessPolicy access;
    private final LearningQueries learning;
    private final ContentCatalog content;
    private final HomeworkQueries homework;
    private final ZoneId zone;
    private final Clock clock;

    DashboardService(StudentDirectory students, AccessPolicy access, LearningQueries learning, ContentCatalog content,
                     HomeworkQueries homework, ZoneId businessZone, Clock clock) {
        this.students = students;
        this.access = access;
        this.learning = learning;
        this.content = content;
        this.homework = homework;
        this.zone = businessZone;
        this.clock = clock;
    }

    ClassDashboard forClass(AuthPrincipal p, UUID classId, int days) {
        access.requireCanManageClass(p, classId);
        ClassRef c = students.findClass(classId).orElseThrow(() -> ApiException.notFound("lớp"));
        int d = clampDays(days);
        Instant now = clock.instant();
        Instant since = startOfWindow(now, d);
        List<StudentRef> roster = students.studentsOfClass(classId);
        List<UUID> ids = roster.stream().map(StudentRef::id).toList();
        Map<UUID, LearningQueries.StudentActivity> act = learning.activity(ids, since, zone).stream()
                .collect(Collectors.toMap(LearningQueries.StudentActivity::studentId, Function.identity()));
        // "Không hoạt động" xét theo lần học gần nhất mọi lúc, không chỉ trong cửa sổ.
        Map<UUID, Instant> lastEver = learning.activity(ids, Instant.EPOCH, zone).stream()
                .collect(Collectors.toMap(LearningQueries.StudentActivity::studentId, LearningQueries.StudentActivity::lastActiveAt));
        List<LearningQueries.SkillCell> cells = learning.skillMatrix(ids);
        Map<UUID, List<LearningQueries.SkillCell>> cellsByStudent = cells.stream()
                .collect(Collectors.groupingBy(LearningQueries.SkillCell::studentId));

        List<StudentOverview> overview = roster.stream().map(s -> {
            LearningQueries.StudentActivity a = act.get(s.id());
            List<LearningQueries.SkillCell> mine = cellsByStudent.getOrDefault(s.id(), List.of());
            Instant last = lastEver.get(s.id());
            List<String> flags = new ArrayList<>();
            if (last == null || Duration.between(last, now).toDays() >= INACTIVE_DAYS) flags.add("INACTIVE");
            if (a != null && a.answered() >= 10 && a.accuracy() < LOW_ACCURACY) flags.add("LOW_ACCURACY");
            int review = (int) mine.stream().filter(LearningQueries.SkillCell::reviewDue).count();
            if (review >= 2) flags.add("REVIEW_DUE");
            return new StudentOverview(s.id(), s.givenName(), s.avatar(), a == null ? 0 : a.answered(),
                    a == null ? 0 : a.accuracy(), a == null ? 0 : a.durationMs() / 60000, a == null ? 0 : a.activeDays(),
                    last, (int) mine.stream().filter(x -> x.mastery() == MasteryLevel.MASTERED).count(), review, flags);
        }).toList();

        // Kỹ năng hiển thị: mọi kỹ năng của lớp ở các môn đã có dữ liệu + kỹ năng đã luyện.
        Set<UUID> practiced = cells.stream().map(LearningQueries.SkillCell::skillId).collect(Collectors.toSet());
        Map<UUID, SkillRef> skillRefs = new LinkedHashMap<>();
        content.skills(practiced).forEach(sr -> skillRefs.put(sr.id(), sr));
        for (String subject : skillRefs.values().stream().map(SkillRef::subjectCode).collect(Collectors.toCollection(TreeSet::new))) {
            content.skillsOf(subject, c.gradeLevel()).forEach(sr -> skillRefs.putIfAbsent(sr.id(), sr));
        }
        List<SkillSummary> skills = skillRefs.values().stream().sorted(Comparator.comparing(SkillRef::code)).map(sr -> {
            List<LearningQueries.SkillCell> col = cells.stream().filter(x -> x.skillId().equals(sr.id())).toList();
            return new SkillSummary(sr.id(), sr.code(), sr.description(), sr.subjectCode(), col.size(),
                    (int) col.stream().filter(x -> x.mastery() == MasteryLevel.MASTERED).count(),
                    Math.round(col.stream().mapToDouble(LearningQueries.SkillCell::recentAccuracy).average().orElse(0) * 1000) / 1000.0);
        }).toList();

        long total = act.values().stream().mapToLong(LearningQueries.StudentActivity::answered).sum();
        long correct = act.values().stream().mapToLong(LearningQueries.StudentActivity::correct).sum();
        return new ClassDashboard(c.id(), c.name(), c.gradeLevel(), d, roster.size(), total,
                total == 0 ? 0 : Math.round(1000.0 * correct / total) / 1000.0, act.size(), overview, skills,
                cells.stream().map(x -> new Cell(x.studentId(), x.skillId(), x.mastery(), x.recentAccuracy(), x.attempts(),
                        x.reviewDue())).toList(),
                homework.forClass(classId));
    }

    StudentDashboard forStudent(AuthPrincipal p, UUID studentId, int days) {
        access.requireCanViewStudent(p, studentId);
        StudentRef s = students.find(studentId).orElseThrow(() -> ApiException.notFound("học sinh"));
        ClassRef c = students.findClass(s.classId()).orElseThrow();
        int d = clampDays(days);
        Instant since = startOfWindow(clock.instant(), d);
        List<LearningQueries.DailyActivity> daily = learning.daily(studentId, since, zone);
        long answered = daily.stream().mapToLong(LearningQueries.DailyActivity::answered).sum();
        long correct = daily.stream().mapToLong(LearningQueries.DailyActivity::correct).sum();
        long ms = daily.stream().mapToLong(LearningQueries.DailyActivity::durationMs).sum();
        Summary summary = new Summary(answered, correct, answered == 0 ? 0 : Math.round(1000.0 * correct / answered) / 1000.0,
                ms / 60000, (int) daily.stream().filter(x -> x.answered() > 0).count());
        return new StudentDashboard(s.id(), s.givenName(), s.avatar(), c.name(), c.gradeLevel(), d, summary, daily,
                learning.skillProgress(studentId), homework.forStudent(studentId));
    }

    static int clampDays(int days) {
        return Math.min(Math.max(days, 1), 90);
    }

    /** Đầu ngày (giờ VN) của ngày đầu tiên trong cửa sổ N ngày tính cả hôm nay. */
    Instant startOfWindow(Instant now, int days) {
        return now.atZone(zone).toLocalDate().minusDays(days - 1L).atStartOfDay(zone).toInstant();
    }
}
