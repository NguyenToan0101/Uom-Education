package vn.uom.homework.internal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.homework.HomeworkQueries;
import vn.uom.homework.internal.Dtos.*;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.LearningEventService;
import vn.uom.learning.LearningModule;
import vn.uom.learning.RecordLearningEvent;
import vn.uom.questionbank.Answer;
import vn.uom.questionbank.QuestionView;
import vn.uom.shared.api.ApiException;
import vn.uom.wellbeing.ScreenTime;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Phía học sinh: danh sách bài, làm bài (tự lưu từng câu), nộp, xem kết quả, làm lại. */
@Service
@Transactional
class StudentHomeworkService implements HomeworkQueries {
    private final HomeworkRepository homeworks;
    private final HomeworkItemRepository items;
    private final HomeworkAttemptRepository attempts;
    private final HomeworkSupport support;
    private final StudentDirectory students;
    private final LearningEventService learning;
    private final ScreenTime screenTime;
    private final HomeworkService teacherSide;
    private final Clock clock;

    StudentHomeworkService(HomeworkRepository homeworks, HomeworkItemRepository items, HomeworkAttemptRepository attempts,
                           HomeworkSupport support, StudentDirectory students, LearningEventService learning,
                           ScreenTime screenTime, HomeworkService teacherSide, Clock clock) {
        this.homeworks = homeworks;
        this.items = items;
        this.attempts = attempts;
        this.support = support;
        this.students = students;
        this.learning = learning;
        this.screenTime = screenTime;
        this.teacherSide = teacherSide;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentHomework> forStudent(UUID studentId) {
        StudentRef s = students.find(studentId).orElseThrow(() -> ApiException.notFound("học sinh"));
        List<Homework> list = homeworks.visibleToClass(s.classId());
        if (list.isEmpty()) return List.of();
        List<UUID> ids = list.stream().map(Homework::getId).toList();
        Map<UUID, List<HomeworkAttempt>> mine = attempts.findByStudentIdAndHomeworkIdIn(studentId, ids).stream()
                .collect(Collectors.groupingBy(a -> a.homeworkId));
        Map<UUID, Long> counts = new HashMap<>();
        items.countByHomework(ids).forEach(r -> counts.put((UUID) r[0], (Long) r[1]));
        Instant now = clock.instant();
        return list.stream().map(h -> {
            List<HomeworkAttempt> as = mine.getOrDefault(h.getId(), List.of());
            List<HomeworkAttempt> done = as.stream().filter(HomeworkAttempt::submitted).toList();
            HomeworkAttempt best = done.stream().max(Comparator.comparing(a -> a.score)).orElse(null);
            String state;
            if (h.status == Homework.Status.CLOSED && done.isEmpty()) state = "CLOSED";
            else if (as.stream().anyMatch(a -> !a.submitted())) state = "IN_PROGRESS";
            else if (!done.isEmpty()) state = "DONE";
            else if (h.pastDue(now)) state = "OVERDUE";
            else state = "TODO";
            return new StudentHomework(h.getId(), h.title, h.subjectCode, h.dueAt, state, done.size(), h.maxAttempts,
                    best == null ? null : best.score, best == null ? null : best.maxScore,
                    done.stream().anyMatch(a -> a.needsGrading), counts.getOrDefault(h.getId(), 0L).intValue());
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClassHomeworkStats> forClass(UUID classId) {
        int n = students.studentsOfClass(classId).size();
        return teacherSide.summaries(homeworks.findByClassIdOrderByCreatedAtDesc(classId), n).stream()
                .filter(s -> !"DRAFT".equals(s.status()))
                .map(s -> new ClassHomeworkStats(s.id(), s.title(), s.status(), s.dueAt(), s.studentCount(),
                        s.submittedCount(), s.averagePercent(), s.needsGradingCount(), s.questionCount()))
                .toList();
    }

    /** Bắt đầu lượt mới, hoặc tiếp tục lượt đang làm dở. */
    AttemptSession start(UUID studentId, UUID homeworkId) {
        Homework h = visible(studentId, homeworkId);
        Optional<HomeworkAttempt> open = attempts.findFirstByHomeworkIdAndStudentIdAndStatus(homeworkId, studentId,
                HomeworkAttempt.Status.IN_PROGRESS);
        if (open.isPresent()) return session(h, open.get());
        if (h.status != Homework.Status.ASSIGNED) {
            throw ApiException.badRequest("HOMEWORK_CLOSED", "Bài này đã đóng rồi con nhé");
        }
        List<HomeworkAttempt> mine = attempts.findByHomeworkIdAndStudentIdOrderByAttemptNo(homeworkId, studentId);
        if (mine.size() >= h.maxAttempts) {
            throw ApiException.badRequest("NO_ATTEMPTS_LEFT", "Con đã làm hết số lần cho phép của bài này");
        }
        screenTime.requireTimeLeft(studentId);
        HomeworkAttempt a = attempts.save(new HomeworkAttempt(homeworkId, studentId, mine.size() + 1, clock.instant()));
        return session(h, a);
    }

    @Transactional(readOnly = true)
    AttemptSession resume(UUID studentId, UUID attemptId) {
        HomeworkAttempt a = own(studentId, attemptId);
        if (a.submitted()) throw ApiException.badRequest("ALREADY_SUBMITTED", "Bài này con đã nộp rồi");
        return session(homeworks.findById(a.homeworkId).orElseThrow(), a);
    }

    /** Tự lưu một câu (gọi mỗi khi học sinh trả lời) – mất mạng giữa chừng không mất bài. */
    void saveAnswer(UUID studentId, UUID attemptId, UUID questionId, Answer answer) {
        HomeworkAttempt a = own(studentId, attemptId);
        if (a.submitted()) throw ApiException.badRequest("ALREADY_SUBMITTED", "Bài này con đã nộp rồi");
        if (items.findByHomeworkIdOrderByPosition(a.homeworkId).stream().noneMatch(i -> i.questionId.equals(questionId))) {
            throw ApiException.notFound("câu hỏi trong bài");
        }
        Map<String, Answer> answers = support.answers(a);
        answers.put(questionId.toString(), answer);
        support.setAnswers(a, answers);
    }

    /** Nộp bài: chấm, ghi kết quả học tập từng câu. Gọi lại khi đã nộp trả về kết quả cũ (idempotent). */
    AttemptResult submit(UUID studentId, UUID attemptId, SubmitRequest req) {
        HomeworkAttempt a = own(studentId, attemptId);
        Homework h = homeworks.findById(a.homeworkId).orElseThrow();
        if (a.submitted()) return result(h, a);

        Map<String, Answer> answers = support.answers(a);
        if (req != null && req.answers() != null) answers.putAll(req.answers());
        support.setAnswers(a, answers);
        HomeworkSupport.Loaded loaded = support.load(h.getId());
        answers.keySet().removeIf(k -> !loaded.contains(UUID.fromString(k)));

        Instant now = clock.instant();
        Map<String, HomeworkGrading.ItemResult> results = HomeworkGrading.gradeAll(loaded.specs(), answers);
        int perQuestionMs = req == null || req.durationMs() == null ? 0 : req.durationMs() / Math.max(1, loaded.items().size());
        for (HomeworkItem it : loaded.items()) {
            QuestionView q = loaded.questions().get(it.questionId);
            String key = it.questionId.toString();
            HomeworkGrading.ItemResult r = results.get(key);
            long eventId = learning.record(new RecordLearningEvent(studentId, LearningModule.HOMEWORK, a.getId().toString(),
                    q.id(), List.copyOf(q.skillIds()), r.correct(), r.score(), r.maxScore(),
                    perQuestionMs > 0 ? perQuestionMs : null, a.attemptNo, now,
                    "HOMEWORK:" + a.getId() + ":" + q.id(), null));
            results.put(key, r.withEvent(eventId));
        }
        support.setResults(a, results);
        a.status = HomeworkAttempt.Status.SUBMITTED;
        a.submittedAt = now;
        a.score = HomeworkGrading.totalScore(results);
        a.maxScore = HomeworkGrading.maxScore(loaded.specs());
        a.needsGrading = HomeworkGrading.needsGrading(results);
        a.late = h.pastDue(now);
        a.durationMs = req == null ? null : req.durationMs();
        return result(h, a);
    }

    @Transactional(readOnly = true)
    AttemptResult getResult(UUID studentId, UUID attemptId) {
        HomeworkAttempt a = own(studentId, attemptId);
        if (!a.submitted()) throw ApiException.badRequest("NOT_SUBMITTED", "Con chưa nộp bài này");
        return result(homeworks.findById(a.homeworkId).orElseThrow(), a);
    }

    /** Lượt đã nộp của học sinh cho một bài (để xem lại). */
    @Transactional(readOnly = true)
    List<AttemptResult> history(UUID studentId, UUID homeworkId) {
        Homework h = visible(studentId, homeworkId);
        return attempts.findByHomeworkIdAndStudentIdOrderByAttemptNo(homeworkId, studentId).stream()
                .filter(HomeworkAttempt::submitted).map(a -> result(h, a)).toList();
    }

    // ---------------------------------------------------------------------------------------------------------

    private AttemptSession session(Homework h, HomeworkAttempt a) {
        HomeworkSupport.Loaded loaded = support.load(h.getId());
        List<StudentQuestion> qs = loaded.items().stream().map(i -> {
            QuestionView q = loaded.questions().get(i.questionId);
            // Hạt giống cố định theo lượt + câu: tải lại trang thấy đúng thứ tự cũ.
            Random rnd = new Random(a.getId().getMostSignificantBits() ^ q.id().getLeastSignificantBits());
            return new StudentQuestion(q.id(), q.type(), q.level(), i.points, q.body().forStudent(rnd));
        }).toList();
        return new AttemptSession(a.getId(), h.getId(), h.title, h.instructions, a.attemptNo, h.maxAttempts, h.dueAt, qs,
                support.answers(a));
    }

    private AttemptResult result(Homework h, HomeworkAttempt a) {
        HomeworkSupport.Loaded loaded = support.load(h.getId());
        Map<String, Answer> answers = support.answers(a);
        Map<String, HomeworkGrading.ItemResult> results = support.results(a);
        int used = (int) attempts.findByHomeworkIdAndStudentIdOrderByAttemptNo(h.getId(), a.studentId).stream()
                .filter(x -> x.submitted() || x.getId().equals(a.getId())).count();
        int left = Math.max(0, h.maxAttempts - used);
        Instant now = clock.instant();
        boolean ended = h.status == Homework.Status.CLOSED || h.pastDue(now);
        boolean reveal = switch (h.showAnswers) {
            case AFTER_SUBMIT -> left == 0 || ended;
            case AFTER_DUE -> ended;
            case NEVER -> false;
        };
        List<ResultItem> list = loaded.items().stream().map(i -> {
            QuestionView q = loaded.questions().get(i.questionId);
            HomeworkGrading.ItemResult r = results.get(i.questionId.toString());
            Random rnd = new Random(a.getId().getMostSignificantBits() ^ q.id().getLeastSignificantBits());
            return new ResultItem(q.id(), i.position, q.type(), i.points, q.body().forStudent(rnd),
                    answers.get(i.questionId.toString()), r == null ? null : r.correct(), r == null ? null : r.score(),
                    r != null && r.pendingManual(), r == null ? Map.of() : r.parts(),
                    reveal ? q.body() : null, reveal ? q.explanation() : null, r == null ? null : r.feedback());
        }).toList();
        boolean canRetry = left > 0 && h.status == Homework.Status.ASSIGNED;
        return new AttemptResult(a.getId(), h.getId(), h.title, a.attemptNo, h.maxAttempts, canRetry ? left : 0,
                a.score, a.maxScore, a.needsGrading, reveal, a.submittedAt, list);
    }

    private Homework visible(UUID studentId, UUID homeworkId) {
        StudentRef s = students.find(studentId).orElseThrow(() -> ApiException.notFound("học sinh"));
        Homework h = homeworks.findById(homeworkId).orElseThrow(() -> ApiException.notFound("bài tập"));
        if (!h.classId.equals(s.classId()) || h.status == Homework.Status.DRAFT) throw ApiException.notFound("bài tập");
        return h;
    }

    private HomeworkAttempt own(UUID studentId, UUID attemptId) {
        HomeworkAttempt a = attempts.findById(attemptId).orElseThrow(() -> ApiException.notFound("bài làm"));
        if (!a.studentId.equals(studentId)) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy bài làm");
        return a;
    }

}
