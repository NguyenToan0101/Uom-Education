package vn.uom.adaptivemath.internal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.adaptivemath.DifficultySelector;
import vn.uom.content.ContentCatalog;
import vn.uom.content.SkillRef;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.*;
import vn.uom.questionbank.*;
import vn.uom.shared.api.ApiException;
import vn.uom.wellbeing.ScreenTime;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Toán thích ứng: chọn kỹ năng (ưu tiên ôn đến hạn), phiên luyện ~10 câu, độ khó điều chỉnh theo từng câu. */
@Service
@Transactional
class PracticeService {
    static final String SUBJECT = "TOAN";
    static final int DEFAULT_TARGET = 10;

    record SkillOption(UUID skillId, String code, String description, String strand, MasteryLevel mastery,
                       double recentAccuracy, int attempts, boolean reviewDue, long questionCount) {}

    record SkillMenu(int gradeLevel, UUID recommendedSkillId, String recommendationReason, List<SkillOption> skills) {}

    record PracticeQuestion(UUID id, QuestionType type, CognitiveLevel level, QuestionBody body) {}

    record SkillInfo(UUID id, String code, String description) {}

    record SessionView(UUID sessionId, SkillInfo skill, int target, int answered, int correct,
                       PracticeQuestion question, boolean finished) {}

    record StartRequest(UUID skillId, @Min(3) Integer target) {}

    record AnswerRequest(@NotNull UUID questionId, @NotNull Answer answer, @Min(0) Integer durationMs) {}

    record Feedback(boolean correct, Map<String, Boolean> parts, QuestionBody solution, String explanation,
                    int answered, int correctCount, int target, MasteryLevel mastery, double recentAccuracy,
                    boolean finished, PracticeQuestion next, boolean leveledUp) {}

    private static final TypeReference<List<UUID>> IDS = new TypeReference<>() {};

    private final PracticeSessionRepository sessions;
    private final StudentDirectory students;
    private final ContentCatalog content;
    private final QuestionBank questionBank;
    private final LearningQueries learningQueries;
    private final LearningEventService learning;
    private final DifficultySelector selector;
    private final ScreenTime screenTime;
    private final ObjectMapper json;
    private final Clock clock;
    private final Random rnd = new SecureRandom();

    PracticeService(PracticeSessionRepository sessions, StudentDirectory students, ContentCatalog content,
                    QuestionBank questionBank, LearningQueries learningQueries, LearningEventService learning,
                    DifficultySelector selector, ScreenTime screenTime, ObjectMapper json, Clock clock) {
        this.sessions = sessions;
        this.students = students;
        this.content = content;
        this.questionBank = questionBank;
        this.learningQueries = learningQueries;
        this.learning = learning;
        this.selector = selector;
        this.screenTime = screenTime;
        this.json = json;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    SkillMenu menu(UUID studentId) {
        StudentRef s = student(studentId);
        List<SkillRef> skills = content.skillsOf(SUBJECT, s.gradeLevel());
        Map<UUID, SkillProgressView> progress = learningQueries.skillProgress(studentId).stream()
                .collect(Collectors.toMap(SkillProgressView::skillId, Function.identity()));
        Map<UUID, Long> counts = questionBank.approvedCountBySkills(skills.stream().map(SkillRef::id).toList(), s.schoolId());
        List<SkillOption> options = skills.stream().map(sk -> {
            SkillProgressView p = progress.get(sk.id());
            return new SkillOption(sk.id(), sk.code(), sk.description(), sk.strand(),
                    p == null ? MasteryLevel.NOT_STARTED : p.mastery(), p == null ? 0 : p.recentAccuracy(),
                    p == null ? 0 : p.attempts(), p != null && p.reviewDue(), counts.getOrDefault(sk.id(), 0L));
        }).toList();
        List<SkillOption> playable = options.stream().filter(o -> o.questionCount() > 0).toList();
        SkillOption rec = playable.stream().filter(SkillOption::reviewDue).findFirst()
                .or(() -> playable.stream().filter(o -> o.mastery() == MasteryLevel.LEARNING)
                        .min(Comparator.comparingDouble(SkillOption::recentAccuracy)))
                .or(() -> playable.stream().filter(o -> o.mastery() == MasteryLevel.NOT_STARTED).findFirst())
                .or(() -> playable.stream().findFirst()).orElse(null);
        String reason = rec == null ? null : rec.reviewDue() ? "Đến lúc ôn lại rồi!"
                : rec.mastery() == MasteryLevel.LEARNING ? "Luyện thêm cho thật giỏi nhé!"
                : rec.mastery() == MasteryLevel.NOT_STARTED ? "Thử kỹ năng mới nào!" : "Ôn lại cho nhớ lâu";
        return new SkillMenu(s.gradeLevel(), rec == null ? null : rec.skillId(), reason, options);
    }

    SessionView start(UUID studentId, StartRequest req) {
        StudentRef s = student(studentId);
        UUID skillId = req == null || req.skillId() == null ? menu(studentId).recommendedSkillId() : req.skillId();
        if (skillId == null) throw ApiException.badRequest("NO_QUESTIONS", "Chưa có bài luyện nào cho lớp của con");
        SkillRef skill = content.skills(List.of(skillId)).stream().findFirst()
                .filter(sk -> SUBJECT.equals(sk.subjectCode()) && sk.gradeLevel() <= s.gradeLevel())
                .orElseThrow(() -> ApiException.notFound("kỹ năng"));
        screenTime.requireTimeLeft(studentId);
        Instant now = clock.instant();
        sessions.openOf(studentId).forEach(old -> old.endedAt = now);
        int target = req == null || req.target() == null ? DEFAULT_TARGET : Math.min(req.target(), 30);
        PracticeSession ps = new PracticeSession(studentId, s.schoolId(), skill.id(), target, now);
        MasteryState m = learningQueries.masteryOf(studentId, skill.id());
        QuestionView q = nextQuestion(ps, selector.next(m, null, 0, 0));
        sessions.save(ps);
        return new SessionView(ps.getId(), info(skill), target, 0, 0, forStudent(q), false);
    }

    @Transactional(readOnly = true)
    SessionView current(UUID studentId, UUID sessionId) {
        PracticeSession ps = own(studentId, sessionId);
        SkillRef skill = content.skills(List.of(ps.skillId)).get(0);
        PracticeQuestion q = ps.ended() || ps.currentQuestionId == null ? null
                : questionBank.find(ps.currentQuestionId).map(this::forStudent).orElse(null);
        return new SessionView(ps.getId(), info(skill), ps.targetCount, ps.answered, ps.correct, q, ps.ended());
    }

    Feedback answer(UUID studentId, UUID sessionId, AnswerRequest req) {
        PracticeSession ps = own(studentId, sessionId);
        if (ps.ended()) throw ApiException.badRequest("SESSION_ENDED", "Phiên luyện tập đã kết thúc");
        if (!req.questionId().equals(ps.currentQuestionId)) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_QUESTION", "Câu hỏi này đã được trả lời rồi");
        }
        QuestionView q = questionBank.find(ps.currentQuestionId).orElseThrow(() -> ApiException.notFound("câu hỏi"));
        GradeResult g = AnswerGrader.grade(q.body(), req.answer(), BigDecimal.ONE);
        boolean ok = Boolean.TRUE.equals(g.correct());
        Instant now = clock.instant();
        int seq = ps.answered + 1;
        // Ghi vào kỹ năng của phiên (và các kỹ năng khác của câu).
        Set<UUID> skillIds = new LinkedHashSet<>(q.skillIds());
        skillIds.add(ps.skillId);
        learning.record(RecordLearningEvent.answer(studentId, LearningModule.ADAPTIVE_MATH, ps.getId().toString(), q.id(),
                List.copyOf(skillIds), ok, g.score(), BigDecimal.ONE, req.durationMs(), 1, now,
                "ADAPTIVE_MATH:" + ps.getId() + ":" + seq));

        ps.answered = seq;
        if (ok) {
            ps.correct++;
            ps.correctStreak++;
            ps.wrongStreak = 0;
        } else {
            ps.wrongStreak++;
            ps.correctStreak = 0;
        }
        ps.lastActivityAt = now;
        MasteryState m = learningQueries.masteryOf(studentId, ps.skillId);
        PracticeQuestion next = null;
        boolean leveledUp = false;
        if (ps.answered >= ps.targetCount) {
            ps.endedAt = now;
            ps.currentQuestionId = null;
        } else {
            CognitiveLevel before = ps.currentLevel;
            CognitiveLevel level = selector.next(m, ps.currentLevel, ps.correctStreak, ps.wrongStreak);
            if (level != before) {
                ps.correctStreak = 0;
                ps.wrongStreak = 0;
            }
            leveledUp = before != null && level.ordinal() > before.ordinal();
            next = forStudent(nextQuestion(ps, level));
        }
        String recent = m.recentResults();
        double acc = recent.isEmpty() ? 0 : Math.round(1000.0 * recent.chars().filter(c -> c == '1').count() / recent.length()) / 1000.0;
        return new Feedback(ok, g.partResults(), q.body(), q.explanation(), ps.answered, ps.correct, ps.targetCount,
                m.level(), acc, ps.ended(), next, leveledUp);
    }

    void end(UUID studentId, UUID sessionId) {
        PracticeSession ps = own(studentId, sessionId);
        if (!ps.ended()) ps.endedAt = clock.instant();
    }

    // ---------------------------------------------------------------------------------------------------------

    private QuestionView nextQuestion(PracticeSession ps, CognitiveLevel level) {
        List<QuestionView> pool = questionBank.approvedBySkill(ps.skillId, ps.schoolId, 300).stream()
                .filter(q -> q.type().isAutoGradable()).toList();
        List<UUID> served = readServed(ps);
        QuestionView q = QuestionPicker.pick(pool, level, served, rnd)
                .orElseThrow(() -> ApiException.badRequest("NO_QUESTIONS", "Kỹ năng này chưa có câu hỏi để luyện"));
        served.add(q.id());
        ps.served = writeServed(served);
        ps.currentQuestionId = q.id();
        ps.currentLevel = level;
        return q;
    }

    private PracticeQuestion forStudent(QuestionView q) {
        return new PracticeQuestion(q.id(), q.type(), q.level(), q.body().forStudent(rnd));
    }

    private static SkillInfo info(SkillRef s) {
        return new SkillInfo(s.id(), s.code(), s.description());
    }

    private List<UUID> readServed(PracticeSession ps) {
        try {
            return new ArrayList<>(json.readValue(ps.served, IDS));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String writeServed(List<UUID> ids) {
        try {
            return json.writeValueAsString(ids);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private StudentRef student(UUID id) {
        return students.find(id).orElseThrow(() -> ApiException.notFound("học sinh"));
    }

    private PracticeSession own(UUID studentId, UUID sessionId) {
        return sessions.findById(sessionId).filter(s -> s.studentId.equals(studentId))
                .orElseThrow(() -> ApiException.notFound("phiên luyện tập"));
    }
}
