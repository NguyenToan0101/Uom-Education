package vn.uom.questionbank.internal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.ai.AiClient;
import vn.uom.content.ContentCatalog;
import vn.uom.content.LessonRef;
import vn.uom.content.SkillRef;
import vn.uom.questionbank.*;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.Role;

import java.time.Clock;
import java.util.*;

@Service
@Transactional
class QuestionService {
    /**
     * @param approve tạo xong duyệt luôn (giáo viên tự soạn / đã xem kỹ câu AI gợi ý) để dùng được ngay trong bài tập
     * @param source  MANUAL (mặc định) | AI | IMPORT – lưu nguồn gốc để thống kê chất lượng câu AI
     */
    record UpsertQuestion(@NotNull QuestionBody body, CognitiveLevel level, UUID lessonId,
                          @NotEmpty Set<UUID> skillIds, String explanation, Boolean approve, String source) {}

    record AiSuggestRequest(@NotNull UUID lessonId, @NotEmpty List<QuestionType> questionTypes,
                            @Min(1) @Max(10) int count, List<CognitiveLevel> levels,
                            @Size(max = 6000) String contextText, @Min(0) @Max(1000) int variation) {}

    /** Một câu nhập hàng loạt: kỹ năng theo MÃ (dễ soạn bằng bảng tính) thay vì id. */
    record ImportQuestion(@NotNull QuestionBody body, CognitiveLevel level, UUID lessonId,
                          @NotEmpty Set<String> skillCodes, String explanation) {}

    record ImportResult(int created, List<String> errors) {}

    static final Map<String, String> SERIES_NAMES = Map.of("KNTT", "Kết nối tri thức với cuộc sống",
            "CTST", "Chân trời sáng tạo", "CD", "Cánh diều");

    private final QuestionRepository repo;
    private final ContentCatalog content;
    private final AiClient ai;
    private final Clock clock;

    QuestionService(QuestionRepository repo, ContentCatalog content, AiClient ai, Clock clock) {
        this.repo = repo;
        this.content = content;
        this.ai = ai;
        this.clock = clock;
    }

    QuestionView create(AuthPrincipal p, @Valid UpsertQuestion req) {
        validate(req.body(), req.skillIds(), req.lessonId());
        // Câu do giáo viên tạo thuộc kho của trường; kho chung do SYSTEM_ADMIN quản lý.
        UUID schoolId = p.has(Role.SYSTEM_ADMIN) ? null : p.schoolId();
        Question.Source source = "AI".equals(req.source()) ? Question.Source.AI : Question.Source.MANUAL;
        Question q = new Question(schoolId, req.body(), req.level(), req.lessonId(), req.skillIds(), req.explanation(),
                source, p.id(), clock.instant());
        if (Boolean.TRUE.equals(req.approve())) q.approve(clock.instant());
        return repo.save(q).view();
    }

    QuestionView update(AuthPrincipal p, UUID id, UpsertQuestion req) {
        Question q = editable(p, id);
        validate(req.body(), req.skillIds(), req.lessonId());
        q.update(req.body(), req.level(), req.lessonId(), req.skillIds(), req.explanation(), clock.instant());
        if (Boolean.TRUE.equals(req.approve())) q.approve(clock.instant());
        return q.view();
    }

    QuestionView approve(AuthPrincipal p, UUID id) {
        Question q = editable(p, id);
        q.approve(clock.instant());
        return q.view();
    }

    QuestionView archive(AuthPrincipal p, UUID id) {
        Question q = editable(p, id);
        q.archive(clock.instant());
        return q.view();
    }

    @Transactional(readOnly = true)
    QuestionView get(AuthPrincipal p, UUID id) {
        return visible(p, id).view();
    }

    @Transactional(readOnly = true)
    List<QuestionView> search(AuthPrincipal p, UUID lessonId, UUID skillId, QuestionType type, CognitiveLevel level,
                              String status, int page, int size) {
        Question.Status st = status == null || status.isBlank() ? null : Question.Status.valueOf(status);
        return repo.search(p.schoolId(), lessonId, skillId, type, level, st, PageRequest.of(page, Math.min(size, 100)))
                .stream().map(Question::view).toList();
    }

    /** Chấm thử một câu trả lời (xem trước như học sinh). Không ghi kết quả học tập. */
    @Transactional(readOnly = true)
    GradeResult tryAnswer(AuthPrincipal p, UUID id, Answer answer) {
        return AnswerGrader.grade(visible(p, id).getBody(), answer, java.math.BigDecimal.ONE);
    }

    /**
     * AI gợi ý câu hỏi cho một bài học. Chỉ gửi nội dung học thuật (bài, kỹ năng, đề câu đã có) – không dữ liệu học sinh.
     * Kết quả KHÔNG được lưu: giáo viên xem, sửa, rồi lưu từng câu (source=AI).
     */
    @Transactional(readOnly = true)
    JsonNode aiSuggest(AuthPrincipal p, AiSuggestRequest req) {
        LessonRef lesson = content.lesson(req.lessonId()).orElseThrow(() -> ApiException.notFound("bài học"));
        List<SkillRef> skills = content.skillsOfLesson(lesson.id());
        if (skills.isEmpty()) throw ApiException.badRequest("LESSON_WITHOUT_SKILLS", "Bài học chưa gắn yêu cầu cần đạt");
        List<String> avoid = repo.byLesson(lesson.id(), p.schoolId(), PageRequest.of(0, 30)).stream()
                .map(q -> q.getBody().stem()).filter(Objects::nonNull).toList();
        List<String> types = req.questionTypes().stream()
                .filter(t -> t != QuestionType.ESSAY).map(Enum::name).distinct().toList();
        if (types.isEmpty()) throw ApiException.badRequest("NO_TYPES", "Chọn ít nhất một loại câu AI hỗ trợ");
        JsonNode res = ai.suggestQuestions(new AiClient.SuggestQuestions(
                p.schoolId() == null ? "system" : p.schoolId().toString(), lesson.subjectCode(),
                content.subjectName(lesson.subjectCode()).orElse(lesson.subjectCode()), lesson.gradeLevel(),
                SERIES_NAMES.get(lesson.bookSeriesCode()), lesson.topicTitle(), lesson.title(),
                skills.stream().map(s -> new AiClient.SkillInfo(s.code(), s.description())).toList(), types,
                req.count(), req.levels() == null ? null : req.levels().stream().map(Enum::name).toList(),
                req.contextText(), avoid, req.variation()));
        // Gắn skillId tương ứng mã kỹ năng để giao diện lưu thẳng.
        Map<String, UUID> idByCode = new HashMap<>();
        skills.forEach(s -> idByCode.put(s.code(), s.id()));
        for (JsonNode q : res.path("questions")) {
            UUID sid = idByCode.get(q.path("skill_code").asText());
            if (q instanceof ObjectNode o && sid != null) o.put("skillId", sid.toString());
        }
        return res;
    }

    /** Nhập hàng loạt câu đã soạn sẵn (đã duyệt luôn). Câu lỗi được báo lại, câu đúng vẫn được lưu. */
    ImportResult importQuestions(AuthPrincipal p, List<ImportQuestion> items) {
        if (items.size() > 500) throw ApiException.badRequest("TOO_MANY", "Tối đa 500 câu mỗi lần nhập");
        UUID schoolId = p.has(Role.SYSTEM_ADMIN) ? null : p.schoolId();
        List<String> errors = new ArrayList<>();
        int created = 0;
        for (int i = 0; i < items.size(); i++) {
            ImportQuestion it = items.get(i);
            try {
                Set<UUID> skillIds = new HashSet<>();
                for (String code : it.skillCodes()) {
                    skillIds.add(content.skillByCode(code)
                            .orElseThrow(() -> ApiException.badRequest("UNKNOWN_SKILL", "Không có kỹ năng " + code)).id());
                }
                validate(it.body(), skillIds, it.lessonId());
                Question q = new Question(schoolId, it.body(), it.level(), it.lessonId(), skillIds, it.explanation(),
                        Question.Source.IMPORT, p.id(), clock.instant());
                q.approve(clock.instant());
                repo.save(q);
                created++;
            } catch (ApiException e) {
                errors.add("Câu " + (i + 1) + ": " + e.getMessage());
            }
        }
        return new ImportResult(created, errors);
    }

    private void validate(QuestionBody body, Set<UUID> skillIds, UUID lessonId) {
        List<String> problems = body.validate();
        if (!problems.isEmpty()) {
            throw ApiException.badRequest("INVALID_QUESTION", String.join("; ", problems));
        }
        if (!content.missingSkills(skillIds).isEmpty()) {
            throw ApiException.badRequest("UNKNOWN_SKILL", "Kỹ năng không tồn tại");
        }
        if (lessonId != null && content.lesson(lessonId).isEmpty()) {
            throw ApiException.badRequest("UNKNOWN_LESSON", "Bài học không tồn tại");
        }
    }

    private Question visible(AuthPrincipal p, UUID id) {
        Question q = repo.findById(id).orElseThrow(() -> ApiException.notFound("câu hỏi"));
        if (q.getSchoolId() != null && !q.getSchoolId().equals(p.schoolId())) throw ApiException.notFound("câu hỏi");
        return q;
    }

    private Question editable(AuthPrincipal p, UUID id) {
        Question q = visible(p, id);
        boolean global = q.getSchoolId() == null;
        if (global ? !p.has(Role.SYSTEM_ADMIN) : !(p.id().equals(q.getCreatedBy()) || p.has(Role.HEAD_TEACHER) || p.has(Role.SCHOOL_ADMIN))) {
            throw ApiException.forbidden();
        }
        return q;
    }
}
