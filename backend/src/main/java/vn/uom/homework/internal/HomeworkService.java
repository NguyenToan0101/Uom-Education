package vn.uom.homework.internal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.ai.AiClient;
import vn.uom.content.ContentCatalog;
import vn.uom.homework.internal.Dtos.*;
import vn.uom.identity.AccessPolicy;
import vn.uom.identity.ClassRef;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.LearningEventService;
import vn.uom.learning.LearningModule;
import vn.uom.learning.RecordLearningEvent;
import vn.uom.notification.NotificationMessage;
import vn.uom.notification.Notifier;
import vn.uom.questionbank.Answer;
import vn.uom.questionbank.QuestionBody;
import vn.uom.questionbank.QuestionBank;
import vn.uom.questionbank.QuestionView;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Phía giáo viên: soạn, giao, đóng bài; xem bài làm; chấm câu tự luận (AI gợi ý, giáo viên chốt). */
@Service
@Transactional
class HomeworkService {
    private final HomeworkRepository homeworks;
    private final HomeworkItemRepository items;
    private final HomeworkAttemptRepository attempts;
    private final HomeworkSupport support;
    private final QuestionBank questionBank;
    private final StudentDirectory students;
    private final AccessPolicy access;
    private final LearningEventService learning;
    private final Notifier notifier;
    private final AiClient ai;
    private final ContentCatalog content;
    private final Clock clock;

    HomeworkService(HomeworkRepository homeworks, HomeworkItemRepository items, HomeworkAttemptRepository attempts,
                    HomeworkSupport support, QuestionBank questionBank, StudentDirectory students, AccessPolicy access,
                    LearningEventService learning, Notifier notifier, AiClient ai, ContentCatalog content, Clock clock) {
        this.homeworks = homeworks;
        this.items = items;
        this.attempts = attempts;
        this.support = support;
        this.questionBank = questionBank;
        this.students = students;
        this.access = access;
        this.learning = learning;
        this.notifier = notifier;
        this.ai = ai;
        this.content = content;
        this.clock = clock;
    }

    HomeworkDetail create(AuthPrincipal p, UpsertHomework req) {
        access.requireCanManageClass(p, req.classId());
        ClassRef c = students.findClass(req.classId()).orElseThrow(() -> ApiException.notFound("lớp"));
        Homework h = new Homework(c.schoolId(), c.id(), p.id(), clock.instant());
        apply(h, req);
        homeworks.save(h);
        replaceItems(h, req.items());
        return detail(p, h.getId());
    }

    HomeworkDetail update(AuthPrincipal p, UUID id, UpsertHomework req) {
        Homework h = managed(p, id);
        if (h.status != Homework.Status.DRAFT) {
            throw ApiException.badRequest("NOT_DRAFT", "Bài đã giao thì không sửa nội dung được (có thể gia hạn)");
        }
        if (!h.classId.equals(req.classId())) throw ApiException.badRequest("CLASS_CHANGED", "Không đổi lớp của bài");
        apply(h, req);
        items.deleteByHomeworkId(h.getId());
        items.flush();
        replaceItems(h, req.items());
        return detail(p, id);
    }

    void delete(AuthPrincipal p, UUID id) {
        Homework h = managed(p, id);
        if (h.status != Homework.Status.DRAFT) throw ApiException.badRequest("NOT_DRAFT", "Chỉ xóa được bài nháp");
        homeworks.delete(h);
    }

    HomeworkDetail assign(AuthPrincipal p, UUID id) {
        Homework h = managed(p, id);
        if (h.status != Homework.Status.DRAFT) throw ApiException.badRequest("NOT_DRAFT", "Bài đã được giao");
        Instant now = clock.instant();
        if (h.dueAt != null && !h.dueAt.isAfter(now)) throw ApiException.badRequest("DUE_IN_PAST", "Hạn nộp phải ở tương lai");
        h.status = Homework.Status.ASSIGNED;
        h.assignedAt = now;
        h.updatedAt = now;
        String due = h.dueAt == null ? "" : " – hạn nộp " + VnTime.format(h.dueAt);
        for (StudentRef s : students.studentsOfClass(h.classId)) {
            notifier.notifyStudent(s.id(), new NotificationMessage("HOMEWORK_ASSIGNED", "Con có bài tập mới!",
                    h.title + due, "/hoc-sinh/bai-tap/" + h.getId()));
            notifier.notifyParentsOf(s.id(), new NotificationMessage("HOMEWORK_ASSIGNED",
                    "Bài tập mới cho " + s.givenName(), h.title + due, "/phu-huynh/hoc-sinh/" + s.id()), true);
        }
        return detail(p, id);
    }

    HomeworkDetail close(AuthPrincipal p, UUID id) {
        Homework h = managed(p, id);
        if (h.status != Homework.Status.ASSIGNED) throw ApiException.badRequest("NOT_ASSIGNED", "Bài chưa được giao");
        h.status = Homework.Status.CLOSED;
        h.updatedAt = clock.instant();
        return detail(p, id);
    }

    HomeworkDetail extend(AuthPrincipal p, UUID id, ExtendDue req) {
        Homework h = managed(p, id);
        if (!req.dueAt().isAfter(clock.instant())) throw ApiException.badRequest("DUE_IN_PAST", "Hạn nộp phải ở tương lai");
        h.dueAt = req.dueAt();
        h.reminderSentAt = null;
        if (h.status == Homework.Status.CLOSED) h.status = Homework.Status.ASSIGNED;
        h.updatedAt = clock.instant();
        return detail(p, id);
    }

    @Transactional(readOnly = true)
    List<HomeworkSummary> listForClass(AuthPrincipal p, UUID classId) {
        access.requireCanManageClass(p, classId);
        List<Homework> list = homeworks.findByClassIdOrderByCreatedAtDesc(classId);
        return summaries(list, students.studentsOfClass(classId).size());
    }

    @Transactional(readOnly = true)
    HomeworkDetail detail(AuthPrincipal p, UUID id) {
        Homework h = managed(p, id);
        List<StudentRef> klass = students.studentsOfClass(h.classId);
        HomeworkSummary summary = summaries(List.of(h), klass.size()).get(0);
        HomeworkSupport.Loaded loaded = support.load(h.getId());
        List<ItemView> itemViews = loaded.items().stream()
                .map(i -> new ItemView(i.position, i.points, loaded.questions().get(i.questionId))).toList();
        Map<UUID, List<HomeworkAttempt>> byStudent = attempts.findByHomeworkIdOrderByStudentIdAscAttemptNoAsc(id).stream()
                .collect(Collectors.groupingBy(a -> a.studentId));
        List<StudentRow> rows = klass.stream().map(s -> {
            List<HomeworkAttempt> as = byStudent.getOrDefault(s.id(), List.of());
            List<HomeworkAttempt> done = as.stream().filter(HomeworkAttempt::submitted).toList();
            HomeworkAttempt best = done.stream().max(Comparator.comparing(a -> a.score)).orElse(null);
            HomeworkAttempt latest = as.isEmpty() ? null : as.get(as.size() - 1);
            return new StudentRow(s.id(), s.givenName(), s.avatar(), done.size(), best == null ? null : best.score,
                    best == null ? null : best.maxScore,
                    done.stream().map(a -> a.submittedAt).max(Comparator.naturalOrder()).orElse(null),
                    done.stream().anyMatch(a -> a.needsGrading),
                    as.stream().anyMatch(a -> !a.submitted()), latest == null ? null : latest.getId(),
                    done.stream().anyMatch(a -> a.late));
        }).toList();
        return new HomeworkDetail(summary, h.instructions, itemViews, rows);
    }

    @Transactional(readOnly = true)
    AttemptReview review(AuthPrincipal p, UUID homeworkId, UUID attemptId) {
        Homework h = managed(p, homeworkId);
        HomeworkAttempt a = attemptOf(h, attemptId);
        return toReview(h, a);
    }

    /** Giáo viên chốt điểm một câu tự luận / trả lời ngắn (hoặc sửa điểm đã chốt). */
    AttemptReview grade(AuthPrincipal p, UUID homeworkId, UUID attemptId, GradeRequest req) {
        Homework h = managed(p, homeworkId);
        HomeworkAttempt a = attemptOf(h, attemptId);
        if (!a.submitted()) throw ApiException.badRequest("NOT_SUBMITTED", "Bài chưa nộp");
        Map<String, HomeworkGrading.ItemResult> results = support.results(a);
        HomeworkGrading.ItemResult r = results.get(req.questionId().toString());
        if (r == null || !r.manual()) throw ApiException.badRequest("NOT_MANUAL", "Câu này được chấm tự động");
        if (req.score().compareTo(r.maxScore()) > 0) {
            throw ApiException.badRequest("SCORE_TOO_HIGH", "Điểm tối đa của câu là " + r.maxScore().stripTrailingZeros().toPlainString());
        }
        QuestionView q = questionBank.find(req.questionId()).orElseThrow(() -> ApiException.notFound("câu hỏi"));
        BigDecimal score = req.score().setScale(2, RoundingMode.HALF_UP);
        long eventId = learning.record(new RecordLearningEvent(a.studentId, LearningModule.HOMEWORK, a.getId().toString(),
                q.id(), List.copyOf(q.skillIds()), score.multiply(BigDecimal.TWO).compareTo(r.maxScore()) >= 0, score,
                r.maxScore(), null, a.attemptNo, clock.instant(), null, r.eventId()));
        results.put(req.questionId().toString(), r.graded(score, blankToNull(req.feedback()), eventId));
        support.setResults(a, results);
        boolean wasPending = a.needsGrading;
        a.score = HomeworkGrading.totalScore(results);
        a.needsGrading = HomeworkGrading.needsGrading(results);
        if (wasPending && !a.needsGrading) {
            notifier.notifyStudent(a.studentId, new NotificationMessage("HOMEWORK_GRADED", "Thầy cô đã chấm bài của con",
                    h.title, "/hoc-sinh/bai-tap/ket-qua/" + a.getId()));
        }
        return toReview(h, a);
    }

    /**
     * AI GỢI Ý điểm cho câu tự luận. Chỉ gửi đề, hướng dẫn chấm và nội dung bài làm (không tên/mã học sinh),
     * và chỉ khi phụ huynh đã đồng ý cho xử lý dữ liệu. Không lưu gì – giáo viên chốt bằng {@link #grade}.
     */
    @Transactional(readOnly = true)
    AiClient.EssaySuggestion aiSuggestGrade(AuthPrincipal p, UUID homeworkId, UUID attemptId, UUID questionId) {
        Homework h = managed(p, homeworkId);
        HomeworkAttempt a = attemptOf(h, attemptId);
        if (!students.hasParentalConsent(a.studentId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CONSENT_REQUIRED",
                    "Phụ huynh của học sinh chưa đồng ý cho dùng AI với bài làm của con – vui lòng chấm tay");
        }
        QuestionView q = questionBank.find(questionId).orElseThrow(() -> ApiException.notFound("câu hỏi"));
        record Open(String stem, String sample, List<QuestionBody.RubricItem> rubric) {}
        Open open = switch (q.body()) {
            case QuestionBody.ShortAnswer s -> new Open(s.stem(), s.sampleAnswer(), s.rubric());
            case QuestionBody.Essay e -> new Open(e.stem(), e.sampleAnswer(), e.rubric());
            default -> throw ApiException.badRequest("NOT_MANUAL", "Câu này được chấm tự động");
        };
        Answer ans = support.answers(a).get(questionId.toString());
        String text = ans instanceof Answer.TextAnswer t && t.text() != null ? t.text() : "";
        int grade = students.findClass(h.classId).map(ClassRef::gradeLevel).orElse(3);
        String subject = h.subjectCode == null ? "Tiếng Việt" : content.subjectName(h.subjectCode).orElse(h.subjectCode);
        BigDecimal points = support.load(h.getId()).items().stream().filter(i -> i.questionId.equals(questionId))
                .map(i -> i.points).findFirst().orElse(BigDecimal.ONE);
        // Thang điểm rubric được quy đổi về điểm của câu trong bài.
        double rubricTotal = open.rubric().stream().mapToDouble(QuestionBody.RubricItem::points).sum();
        double factor = rubricTotal > 0 ? points.doubleValue() / rubricTotal : 1;
        List<AiClient.RubricItem> rubric = open.rubric().stream()
                .map(r -> new AiClient.RubricItem(r.criterion(), Math.max(0.25, Math.round(r.points() * factor * 4) / 4.0),
                        r.guidance())).toList();
        return ai.gradeEssay(new AiClient.GradeEssay(h.schoolId.toString(), subject, grade, open.stem(), open.sample(),
                rubric, text));
    }

    // ---------------------------------------------------------------------------------------------------------

    private void apply(Homework h, UpsertHomework req) {
        h.title = req.title().trim();
        h.instructions = blankToNull(req.instructions());
        h.subjectCode = blankToNull(req.subjectCode());
        if (h.subjectCode != null && content.subjectName(h.subjectCode).isEmpty()) {
            throw ApiException.badRequest("UNKNOWN_SUBJECT", "Môn học không tồn tại");
        }
        h.dueAt = req.dueAt();
        h.maxAttempts = req.maxAttempts() == null ? 3 : req.maxAttempts();
        h.showAnswers = req.showAnswers() == null ? Homework.ShowAnswers.AFTER_SUBMIT : req.showAnswers();
        h.updatedAt = clock.instant();
    }

    private void replaceItems(Homework h, List<ItemInput> input) {
        Set<UUID> ids = new LinkedHashSet<>();
        input.forEach(i -> ids.add(i.questionId()));
        if (ids.size() != input.size()) throw ApiException.badRequest("DUPLICATE_QUESTION", "Một câu hỏi bị chọn hai lần");
        Map<UUID, QuestionView> found = questionBank.findAll(ids).stream()
                .collect(Collectors.toMap(QuestionView::id, q -> q));
        for (UUID id : ids) {
            QuestionView q = found.get(id);
            if (q == null || !q.visibleTo(h.schoolId)) throw ApiException.badRequest("UNKNOWN_QUESTION", "Câu hỏi không tồn tại");
            if (!q.isApproved()) throw ApiException.badRequest("QUESTION_NOT_APPROVED", "Chỉ dùng được câu hỏi đã duyệt");
        }
        int pos = 0;
        for (ItemInput i : input) {
            items.save(new HomeworkItem(h.getId(), ++pos, i.questionId(), i.points() == null ? BigDecimal.ONE : i.points()));
        }
    }

    List<HomeworkSummary> summaries(List<Homework> list, int studentCount) {
        if (list.isEmpty()) return List.of();
        List<UUID> ids = list.stream().map(Homework::getId).toList();
        Map<UUID, Long> counts = new HashMap<>();
        items.countByHomework(ids).forEach(r -> counts.put((UUID) r[0], (Long) r[1]));
        Map<UUID, List<HomeworkAttempt>> byHw = attempts.findByHomeworkIdIn(ids).stream()
                .filter(HomeworkAttempt::submitted).collect(Collectors.groupingBy(a -> a.homeworkId));
        return list.stream().map(h -> {
            List<HomeworkAttempt> done = byHw.getOrDefault(h.getId(), List.of());
            Map<UUID, HomeworkAttempt> best = new HashMap<>();
            for (HomeworkAttempt a : done) best.merge(a.studentId, a, (x, y) -> x.score.compareTo(y.score) >= 0 ? x : y);
            Double avg = best.isEmpty() ? null : best.values().stream()
                    .mapToDouble(a -> a.maxScore.signum() == 0 ? 0 : a.score.doubleValue() / a.maxScore.doubleValue())
                    .average().stream().map(x -> Math.round(x * 1000) / 10.0).findFirst().orElse(0);
            int needs = (int) done.stream().filter(a -> a.needsGrading).count();
            return new HomeworkSummary(h.getId(), h.classId, h.title, h.subjectCode, h.status.name(), h.dueAt,
                    h.maxAttempts, h.showAnswers.name(), h.assignedAt, h.createdAt,
                    counts.getOrDefault(h.getId(), 0L).intValue(), studentCount, best.size(), avg, needs);
        }).toList();
    }

    private AttemptReview toReview(Homework h, HomeworkAttempt a) {
        HomeworkSupport.Loaded loaded = support.load(h.getId());
        Map<String, Answer> answers = support.answers(a);
        Map<String, HomeworkGrading.ItemResult> results = support.results(a);
        List<ReviewItem> list = loaded.items().stream().map(i -> new ReviewItem(i.position, i.points,
                loaded.questions().get(i.questionId), answers.get(i.questionId.toString()),
                results.get(i.questionId.toString()))).toList();
        String name = students.find(a.studentId).map(StudentRef::givenName).orElse("");
        return new AttemptReview(a.getId(), h.getId(), a.studentId, name, a.attemptNo, a.status.name(), a.score,
                a.maxScore, a.needsGrading, a.late, a.startedAt, a.submittedAt, a.durationMs, list);
    }

    private HomeworkAttempt attemptOf(Homework h, UUID attemptId) {
        return attempts.findById(attemptId).filter(x -> x.homeworkId.equals(h.getId()))
                .orElseThrow(() -> ApiException.notFound("bài làm"));
    }

    private Homework managed(AuthPrincipal p, UUID id) {
        Homework h = homeworks.findById(id).orElseThrow(() -> ApiException.notFound("bài tập"));
        access.requireCanManageClass(p, h.classId);
        return h;
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
