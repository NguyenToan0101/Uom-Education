package vn.uom.reading.internal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.uom.ai.AiClient;
import vn.uom.content.ContentCatalog;
import vn.uom.identity.AccessPolicy;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.LearningEventService;
import vn.uom.learning.LearningModule;
import vn.uom.learning.RecordLearningEvent;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.Role;
import vn.uom.shared.storage.BlobStore;
import vn.uom.wellbeing.ScreenTime;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Luyện đọc: học sinh ghi âm bài đọc → lưu tạm (MinIO) → AI service nhận dạng giọng nói và so khớp từng tiếng.
 * Chỉ chạy khi phụ huynh đã đồng ý (giọng nói là dữ liệu cá nhân). Âm thanh tự xóa sau N ngày ({@link AudioRetentionJob}).
 */
@Service
class ReadingService {
    private static final Logger log = LoggerFactory.getLogger(ReadingService.class);
    static final long MAX_AUDIO_BYTES = 10L * 1024 * 1024;
    static final double PASS_ACCURACY = 0.8;

    record PassageCard(UUID id, String title, int gradeLevel, int wordCount, Integer bestStars, int attempts) {}

    record PassageView(UUID id, String title, String body, int gradeLevel, UUID skillId) {}

    /** Cho giáo viên: thêm số tiếng và cờ "bài của trường" (sửa/lưu trữ được) hay bài mẫu hệ thống. */
    record StaffPassage(UUID id, String title, String body, int gradeLevel, UUID skillId, int wordCount, UUID schoolId) {}

    record AttemptView(UUID id, UUID passageId, String passageTitle, String status, BigDecimal accuracy,
                       BigDecimal wordsPerMinute, Integer stars, Integer durationMs, boolean hasAudio, Instant createdAt,
                       JsonNode result) {}

    record ClassAttemptRow(UUID id, UUID studentId, String givenName, String passageTitle, String status,
                           BigDecimal accuracy, BigDecimal wordsPerMinute, Integer stars, boolean hasAudio,
                           Instant createdAt, Integer toneErrors, Integer missed) {}

    record CreatePassage(@NotBlank @Size(max = 200) String title, @NotBlank @Size(max = 3000) String body,
                         @Min(1) @Max(5) int gradeLevel, @NotNull UUID skillId) {}

    record AudioFile(byte[] data, String contentType) {}

    private final ReadingPassageRepository passages;
    private final ReadingAttemptRepository attempts;
    private final StudentDirectory students;
    private final AccessPolicy access;
    private final BlobStore blobs;
    private final AiClient ai;
    private final LearningEventService learning;
    private final ScreenTime screenTime;
    private final ContentCatalog content;
    private final ObjectMapper json;
    private final Clock clock;

    ReadingService(ReadingPassageRepository passages, ReadingAttemptRepository attempts, StudentDirectory students,
                   AccessPolicy access, BlobStore blobs, AiClient ai, LearningEventService learning, ScreenTime screenTime,
                   ContentCatalog content, ObjectMapper json, Clock clock) {
        this.passages = passages;
        this.attempts = attempts;
        this.students = students;
        this.access = access;
        this.blobs = blobs;
        this.ai = ai;
        this.learning = learning;
        this.screenTime = screenTime;
        this.content = content;
        this.json = json;
        this.clock = clock;
    }

    List<PassageCard> passagesFor(UUID studentId) {
        StudentRef s = student(studentId);
        List<ReadingAttempt> mine = attempts.findByStudentIdOrderByCreatedAtDesc(studentId, PageRequest.of(0, 500));
        Map<UUID, List<ReadingAttempt>> byPassage = mine.stream().collect(Collectors.groupingBy(a -> a.passageId));
        return passages.forGrade(s.gradeLevel(), s.schoolId()).stream().map(p -> {
            List<ReadingAttempt> as = byPassage.getOrDefault(p.getId(), List.of());
            Integer best = as.stream().map(a -> a.stars).filter(Objects::nonNull).max(Integer::compare).orElse(null);
            return new PassageCard(p.getId(), p.title, p.gradeLevel, wordCount(p.body), best, as.size());
        }).toList();
    }

    PassageView passage(UUID studentId, UUID passageId) {
        StudentRef s = student(studentId);
        ReadingPassage p = passages.findById(passageId)
                .filter(x -> x.schoolId == null || x.schoolId.equals(s.schoolId()))
                .orElseThrow(() -> ApiException.notFound("bài đọc"));
        return new PassageView(p.getId(), p.title, p.body, p.gradeLevel, p.skillId);
    }

    /** Không bọc transaction: lưu lượt đọc trước, gọi AI (có thể vài giây), rồi lưu kết quả. */
    AttemptView submit(UUID studentId, UUID passageId, MultipartFile audio, Integer durationMs) {
        StudentRef s = student(studentId);
        PassageView p = passage(studentId, passageId);
        if (!students.hasParentalConsent(studentId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CONSENT_REQUIRED",
                    "Bố mẹ con cần đồng ý trong ứng dụng phụ huynh trước khi con dùng Luyện đọc nhé!");
        }
        screenTime.requireTimeLeft(studentId);
        String type = audio.getContentType() == null ? "" : audio.getContentType();
        if (!type.startsWith("audio/")) throw ApiException.badRequest("UNSUPPORTED_AUDIO", "Tệp không phải âm thanh");
        if (audio.isEmpty() || audio.getSize() > MAX_AUDIO_BYTES) {
            throw ApiException.badRequest("AUDIO_SIZE", "Bản ghi rỗng hoặc quá dài (tối đa 10 MB)");
        }
        byte[] data;
        try {
            data = audio.getBytes();
        } catch (IOException e) {
            throw ApiException.badRequest("AUDIO_READ", "Không đọc được bản ghi");
        }
        Instant now = clock.instant();
        ReadingAttempt a = new ReadingAttempt(passageId, studentId, s.schoolId(), durationMs, now);
        a.audioKey = "reading/" + s.schoolId() + "/" + studentId + "/" + a.getId();
        a.audioContentType = type;
        blobs.put(a.audioKey, data, type);
        a = attempts.save(a);

        JsonNode res;
        try {
            res = ai.assessReading(data, type, p.body(), durationMs, s.schoolId().toString());
        } catch (ApiException e) {
            a.status = "FAILED";
            attempts.save(a);
            throw e;
        }
        a.status = "ASSESSED";
        a.assessedAt = clock.instant();
        a.accuracy = BigDecimal.valueOf(res.path("accuracy").asDouble()).setScale(3, RoundingMode.HALF_UP);
        a.wordsPerMinute = res.hasNonNull("words_per_minute")
                ? BigDecimal.valueOf(res.get("words_per_minute").asDouble()).setScale(1, RoundingMode.HALF_UP) : null;
        a.stars = res.path("stars").asInt();
        a.result = res.toString();
        a = attempts.save(a);
        try {
            learning.record(RecordLearningEvent.answer(studentId, LearningModule.READING, a.getId().toString(), null,
                    List.of(p.skillId()), a.accuracy.doubleValue() >= PASS_ACCURACY, a.accuracy, BigDecimal.ONE,
                    durationMs, 1, now, "READING:" + a.getId()));
        } catch (RuntimeException e) {
            log.error("Không ghi được kết quả học tập cho lượt đọc {}", a.getId(), e);
        }
        return view(a, p.title());
    }

    AttemptView result(AuthPrincipal p, UUID attemptId) {
        ReadingAttempt a = attempts.findById(attemptId).orElseThrow(() -> ApiException.notFound("lượt đọc"));
        access.requireCanViewStudent(p, a.studentId);
        return view(a, passages.findById(a.passageId).map(x -> x.title).orElse(""));
    }

    List<AttemptView> ofStudent(AuthPrincipal p, UUID studentId) {
        access.requireCanViewStudent(p, studentId);
        Map<UUID, String> titles = new HashMap<>();
        return attempts.findByStudentIdOrderByCreatedAtDesc(studentId, PageRequest.of(0, 50)).stream()
                .map(a -> view(a, titles.computeIfAbsent(a.passageId,
                        id -> passages.findById(id).map(x -> x.title).orElse("")))).toList();
    }

    List<ClassAttemptRow> ofClass(AuthPrincipal p, UUID classId, int days) {
        access.requireCanManageClass(p, classId);
        Map<UUID, StudentRef> roster = students.studentsOfClass(classId).stream()
                .collect(Collectors.toMap(StudentRef::id, s -> s));
        if (roster.isEmpty()) return List.of();
        Instant since = clock.instant().minus(Duration.ofDays(Math.min(Math.max(days, 1), 90)));
        Map<UUID, String> titles = new HashMap<>();
        return attempts.recentOf(roster.keySet(), since).stream().map(a -> {
            JsonNode r = parse(a.result);
            return new ClassAttemptRow(a.getId(), a.studentId, roster.get(a.studentId).givenName(),
                    titles.computeIfAbsent(a.passageId, id -> passages.findById(id).map(x -> x.title).orElse("")),
                    a.status, a.accuracy, a.wordsPerMinute, a.stars, a.hasAudio(), a.createdAt,
                    r == null ? null : r.path("tone_errors").asInt(), r == null ? null : r.path("missed").asInt());
        }).toList();
    }

    /** Nghe lại bản ghi (giáo viên lớp / phụ huynh đã đồng ý / chính học sinh) khi chưa bị xóa theo hạn lưu. */
    AudioFile audio(AuthPrincipal p, UUID attemptId) {
        ReadingAttempt a = attempts.findById(attemptId).orElseThrow(() -> ApiException.notFound("lượt đọc"));
        access.requireCanViewStudent(p, a.studentId);
        if (!a.hasAudio()) throw new ApiException(HttpStatus.GONE, "AUDIO_DELETED", "Bản ghi đã được tự động xóa theo hạn lưu trữ");
        byte[] data = blobs.get(a.audioKey).orElseThrow(() -> ApiException.notFound("bản ghi"));
        return new AudioFile(data, a.audioContentType);
    }

    PassageView create(AuthPrincipal p, CreatePassage req) {
        if (content.skills(List.of(req.skillId())).isEmpty()) throw ApiException.badRequest("UNKNOWN_SKILL", "Kỹ năng không tồn tại");
        UUID school = p.has(Role.SYSTEM_ADMIN) ? null : p.schoolId();
        ReadingPassage rp = passages.save(new ReadingPassage(school, req.gradeLevel(), req.title().trim(), req.body().trim(),
                req.skillId(), p.id(), clock.instant()));
        return new PassageView(rp.getId(), rp.title, rp.body, rp.gradeLevel, rp.skillId);
    }

    List<StaffPassage> listForStaff(AuthPrincipal p) {
        return passages.forSchool(p.schoolId()).stream()
                .map(x -> new StaffPassage(x.getId(), x.title, x.body, x.gradeLevel, x.skillId, wordCount(x.body), x.schoolId))
                .toList();
    }

    void archive(AuthPrincipal p, UUID passageId) {
        ReadingPassage rp = passages.findById(passageId).orElseThrow(() -> ApiException.notFound("bài đọc"));
        boolean own = rp.schoolId != null && rp.schoolId.equals(p.schoolId());
        if (!(own || (rp.schoolId == null && p.has(Role.SYSTEM_ADMIN)))) throw ApiException.forbidden();
        rp.status = "ARCHIVED";
        passages.save(rp);
    }

    // ---------------------------------------------------------------------------------------------------------

    private AttemptView view(ReadingAttempt a, String title) {
        return new AttemptView(a.getId(), a.passageId, title, a.status, a.accuracy, a.wordsPerMinute, a.stars,
                a.durationMs, a.hasAudio(), a.createdAt, parse(a.result));
    }

    private JsonNode parse(String s) {
        if (s == null) return null;
        try {
            return json.readTree(s);
        } catch (Exception e) {
            return null;
        }
    }

    static int wordCount(String text) {
        return text.isBlank() ? 0 : text.trim().split("\\s+").length;
    }

    private StudentRef student(UUID id) {
        return students.find(id).orElseThrow(() -> ApiException.notFound("học sinh"));
    }
}
