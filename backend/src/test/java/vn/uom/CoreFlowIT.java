package vn.uom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import vn.uom.content.ContentCatalog;
import vn.uom.learning.LearningEventService;
import vn.uom.learning.LearningModule;
import vn.uom.learning.RecordLearningEvent;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Luồng lõi end-to-end trên PostgreSQL thật (Flyway + Hibernate validate):
 * đăng nhập học sinh bằng hình / QR, khóa khi sai nhiều, phân quyền theo dữ liệu, ghi kết quả học tập,
 * tiến độ kỹ năng, phần thưởng bất đồng bộ, ngân hàng câu hỏi. Cần Docker.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "uom.dev-seed=true",
        "uom.security.login-guard=memory",
        "uom.security.jwt-secret=dGVzdC1vbmx5LWp3dC1zZWNyZXQtdGhhdC1pcy1sb25nLWVub3VnaC0xMjM0NTY=",
        "uom.crypto.field-encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "management.health.redis.enabled=false",
})
@Testcontainers(disabledWithoutDocker = true)
class CoreFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort int port;
    @Autowired LearningEventService learningEvents;
    @Autowired ContentCatalog content;
    final ObjectMapper json = new ObjectMapper();
    RestClient http;

    @BeforeEach
    void setUp() {
        http = RestClient.builder().baseUrl("http://localhost:" + port)
                .defaultStatusHandler(HttpStatusCode::isError, (req, res) -> {})   // tự kiểm tra mã lỗi
                .build();
    }

    record Resp(int status, JsonNode body) {}

    Resp call(String method, String path, String token, Object body) {
        var spec = http.method(org.springframework.http.HttpMethod.valueOf(method)).uri(path);
        if (token != null) spec = spec.header("Authorization", "Bearer " + token);
        if (body != null) spec = spec.contentType(MediaType.APPLICATION_JSON).body(body);
        return spec.exchange((req, res) -> {
            byte[] bytes = res.getBody().readAllBytes();
            return new Resp(res.getStatusCode().value(), bytes.length == 0 ? null : json.readTree(bytes));
        });
    }

    UUID studentIdByName(String name) {
        JsonNode roster = call("GET", "/api/auth/classes/um2a26/roster", null, null).body();
        for (JsonNode s : roster.get("students")) {
            if (s.get("givenName").asText().equals(name)) return UUID.fromString(s.get("studentId").asText());
        }
        throw new AssertionError("Không thấy " + name);
    }

    String pictureLogin(UUID studentId, String a, String b) {
        Resp r = call("POST", "/api/auth/student/picture-login", null,
                Map.of("classCode", "UM2A26", "studentId", studentId, "animals", List.of(a, b)));
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("accessToken").asText();
    }

    String adultLogin(String email) {
        Resp r = call("POST", "/api/auth/login", null, Map.of("email", email, "password", "matkhau123"));
        assertThat(r.status()).isEqualTo(200);
        return r.body().get("accessToken").asText();
    }

    @Test
    void rosterShowsGivenNamesOnly() {
        Resp r = call("GET", "/api/auth/classes/UM2A26/roster", null, null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body().get("className").asText()).isEqualTo("2A");
        assertThat(r.body().get("students")).hasSize(4);
        assertThat(r.body().toString()).doesNotContain("Nguyễn Minh An");
        assertThat(call("GET", "/api/auth/classes/ZZZZZZ/roster", null, null).status()).isEqualTo(404);
    }

    @Test
    void pictureLoginOrderMattersAndLocksAfterFiveFailures() {
        UUID an = studentIdByName("An");
        assertThat(call("POST", "/api/auth/student/picture-login", null,
                Map.of("classCode", "UM2A26", "studentId", an, "animals", List.of("CHO", "MEO"))).status()).isEqualTo(401);
        pictureLogin(an, "MEO", "CHO");

        UUID binh = studentIdByName("Bình");
        for (int i = 0; i < 5; i++) {
            call("POST", "/api/auth/student/picture-login", null,
                    Map.of("classCode", "UM2A26", "studentId", binh, "animals", List.of("MEO", "CHO")));
        }
        Resp locked = call("POST", "/api/auth/student/picture-login", null,
                Map.of("classCode", "UM2A26", "studentId", binh, "animals", List.of("VOI", "CA")));
        assertThat(locked.status()).isEqualTo(423);

        // Giáo viên mở khóa
        String teacher = adultLogin("co.lan@demo.uom.vn");
        UUID classId = UUID.fromString(call("GET", "/api/classes/mine", teacher, null).body().get(0).get("id").asText());
        assertThat(call("POST", "/api/classes/" + classId + "/students/" + binh + "/unlock", teacher, null).status()).isEqualTo(204);
        pictureLogin(binh, "VOI", "CA");
    }

    @Test
    void qrCardLoginAndReissueInvalidatesOldCard() {
        String teacher = adultLogin("co.lan@demo.uom.vn");
        UUID classId = UUID.fromString(call("GET", "/api/classes/mine", teacher, null).body().get(0).get("id").asText());
        UUID chi = studentIdByName("Chi");

        Resp cards = call("POST", "/api/classes/" + classId + "/login-cards", teacher, Map.of("studentIds", List.of(chi)));
        assertThat(cards.body()).hasSize(1);
        assertThat(cards.body().get(0).get("fullName").asText()).isEqualTo("Lê Bảo Chi");
        String token = cards.body().get(0).get("qrToken").asText();
        assertThat(call("POST", "/api/auth/student/qr-login", null, Map.of("token", token)).status()).isEqualTo(200);

        call("POST", "/api/classes/" + classId + "/login-cards", teacher, Map.of("studentIds", List.of(chi)));
        assertThat(call("POST", "/api/auth/student/qr-login", null, Map.of("token", token)).status()).isEqualTo(401);
    }

    @Test
    void dataAccessIsScopedByRelationship() {
        UUID an = studentIdByName("An");
        UUID dung = studentIdByName("Dũng");
        String anToken = pictureLogin(an, "MEO", "CHO");
        String parent = adultLogin("phuhuynh@demo.uom.vn");

        assertThat(call("GET", "/api/students/" + an + "/skill-progress", anToken, null).status()).isEqualTo(200);
        assertThat(call("GET", "/api/students/" + dung + "/skill-progress", anToken, null).status()).isEqualTo(403);
        assertThat(call("GET", "/api/students/" + an + "/skill-progress", parent, null).status()).isEqualTo(200);
        assertThat(call("GET", "/api/students/" + dung + "/skill-progress", parent, null).status()).isEqualTo(403);
        // Học sinh không vào được API quản lý lớp / ngân hàng câu hỏi (có đáp án)
        assertThat(call("GET", "/api/classes/mine", anToken, null).status()).isEqualTo(403);
        assertThat(call("GET", "/api/questions", anToken, null).status()).isEqualTo(403);
        assertThat(call("GET", "/api/students/" + an + "/skill-progress", null, null).status()).isEqualTo(401);
    }

    @Test
    void parentLosesAccessWhenConsentRevoked() {
        UUID an = studentIdByName("An");
        String parent = adultLogin("phuhuynh@demo.uom.vn");
        assertThat(call("DELETE", "/api/parent/children/" + an + "/consent", parent, null).status()).isEqualTo(204);
        assertThat(call("GET", "/api/students/" + an + "/rewards", parent, null).status()).isEqualTo(403);
        assertThat(call("POST", "/api/parent/children/" + an + "/consent", parent, Map.of("termsVersion", "2026-01")).status())
                .isEqualTo(204);
        assertThat(call("GET", "/api/students/" + an + "/rewards", parent, null).status()).isEqualTo(200);
    }

    @Test
    void learningEventsDriveMasteryAndRewards() throws Exception {
        UUID dung = studentIdByName("Dũng");
        UUID skill = content.skillByCode("TOAN.2.PT.01").orElseThrow().id();
        for (int i = 0; i < 5; i++) {
            String key = "it:hw-1:" + i;
            var cmd = RecordLearningEvent.answer(dung, LearningModule.HOMEWORK, "hw-1", null, List.of(skill), true,
                    BigDecimal.ONE, BigDecimal.ONE, 4000, 1, null, key);
            long id = learningEvents.record(cmd);
            assertThat(learningEvents.record(cmd)).isEqualTo(id);   // gửi lại không ghi trùng
        }
        String teacher = adultLogin("co.lan@demo.uom.vn");
        JsonNode progress = call("GET", "/api/students/" + dung + "/skill-progress", teacher, null).body();
        assertThat(progress).hasSize(1);
        assertThat(progress.get(0).get("mastery").asText()).isEqualTo("MASTERED");
        assertThat(progress.get(0).get("attempts").asInt()).isEqualTo(5);

        // Phần thưởng chạy bất đồng bộ sau commit
        JsonNode rewards = eventually(() -> {
            JsonNode r = call("GET", "/api/students/" + dung + "/rewards", teacher, null).body();
            return r.get("totalStars").asInt() == 5 && r.get("badges").size() >= 2 ? r : null;
        });
        assertThat(rewards.get("currentStreak").asInt()).isEqualTo(1);
        assertThat(rewards.get("badges").findValuesAsText("code")).contains("FIRST_STEP", "SKILL_MASTER");

        String dungToken = pictureLogin(dung, "KHI", "RUA");
        JsonNode notes = eventually(() -> {
            JsonNode n = call("GET", "/api/notifications", dungToken, null).body();
            return n.size() >= 2 ? n : null;
        });
        assertThat(notes.get(0).get("type").asText()).isEqualTo("BADGE_AWARDED");
    }

    @Test
    void questionBankValidatesAndSearches() {
        String teacher = adultLogin("co.lan@demo.uom.vn");
        UUID skill = content.skillByCode("TOAN.2.PT.01").orElseThrow().id();
        JsonNode found = call("GET", "/api/questions?skillId=" + skill, teacher, null).body();
        assertThat(found.size()).isGreaterThanOrEqualTo(3);
        assertThat(found.get(0).get("body").get("type")).isNotNull();

        Resp bad = call("POST", "/api/questions", teacher, Map.of(
                "body", Map.of("type", "SINGLE_CHOICE", "stem", "1 + 1 = ?", "mediaIds", List.of(),
                        "options", List.of(Map.of("id", "a", "text", "2"), Map.of("id", "b", "text", "3")),
                        "correctOptionId", "z"),
                "skillIds", List.of(skill)));
        assertThat(bad.status()).isEqualTo(400);
        assertThat(bad.body().get("code").asText()).isEqualTo("INVALID_QUESTION");

        Resp ok = call("POST", "/api/questions", teacher, Map.of(
                "body", Map.of("type", "SINGLE_CHOICE", "stem", "1 + 1 = ?", "mediaIds", List.of(),
                        "options", List.of(Map.of("id", "a", "text", "2"), Map.of("id", "b", "text", "3")),
                        "correctOptionId", "a"),
                "level", "M1", "skillIds", List.of(skill)));
        assertThat(ok.status()).isEqualTo(201);
        String id = ok.body().get("id").asText();
        Resp tried = call("POST", "/api/questions/" + id + "/try", teacher, Map.of("type", "SINGLE_CHOICE", "optionId", "a"));
        assertThat(tried.body().get("correct").asBoolean()).isTrue();
    }

    static <T> T eventually(Supplier<T> probe) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            T v = probe.get();
            if (v != null) return v;
            Thread.sleep(200);
        }
        throw new AssertionError("Hết thời gian chờ");
    }
}
