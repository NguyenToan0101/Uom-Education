package vn.uom.ai.internal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import vn.uom.ai.AiClient;
import vn.uom.ai.AiProperties;
import vn.uom.shared.api.ApiException;

import java.util.function.Supplier;

@Service
class HttpAiClient implements AiClient {
    private static final Logger log = LoggerFactory.getLogger(HttpAiClient.class);

    private final RestClient http;
    /** AI service dùng snake_case. */
    private final ObjectMapper snake;
    private final ObjectMapper json;

    HttpAiClient(AiProperties props, ObjectMapper json) {
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(5000);
        rf.setReadTimeout((int) props.timeout().toMillis());
        RestClient.Builder b = RestClient.builder().baseUrl(props.baseUrl()).requestFactory(rf);
        if (props.serviceToken() != null && !props.serviceToken().isBlank()) {
            b.defaultHeader("X-Service-Token", props.serviceToken());
        }
        this.http = b.build();
        this.json = json;
        this.snake = json.copy().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    }

    @Override
    public JsonNode suggestQuestions(SuggestQuestions req) {
        JsonNode body = snake.valueToTree(req);
        return call(() -> http.post().uri("/questions/suggest").contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(JsonNode.class));
    }

    @Override
    public EssaySuggestion gradeEssay(GradeEssay req) {
        JsonNode body = snake.valueToTree(req);
        JsonNode res = call(() -> http.post().uri("/grading/essay").contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(JsonNode.class));
        return snake.convertValue(stripUnknown(res), EssaySuggestion.class);
    }

    @Override
    public JsonNode assessReading(byte[] audio, String contentType, String referenceText, Integer durationMs, String schoolId) {
        var parts = new LinkedMultiValueMap<String, Object>();
        HttpHeaders audioHeaders = new HttpHeaders();
        audioHeaders.setContentType(MediaType.parseMediaType(contentType));
        audioHeaders.setContentDispositionFormData("audio", "doc" + extension(contentType));
        parts.add("audio", new org.springframework.http.HttpEntity<>(new ByteArrayResource(audio) {
            @Override public String getFilename() { return "doc" + extension(contentType); }
        }, audioHeaders));
        parts.add("reference_text", referenceText);
        if (durationMs != null) parts.add("duration_ms", durationMs.toString());
        parts.add("school_id", schoolId);
        return call(() -> http.post().uri("/reading/assess").contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts).retrieve().body(JsonNode.class));
    }

    private JsonNode stripUnknown(JsonNode n) {
        if (n instanceof ObjectNode o) o.remove("template");
        return n;
    }

    private static String extension(String contentType) {
        if (contentType.contains("webm")) return ".webm";
        if (contentType.contains("ogg")) return ".ogg";
        if (contentType.contains("wav")) return ".wav";
        if (contentType.contains("mp4") || contentType.contains("m4a") || contentType.contains("aac")) return ".m4a";
        return ".mp3";
    }

    private <T> T call(Supplier<T> s) {
        try {
            return s.get();
        } catch (RestClientResponseException e) {
            String message = "Dịch vụ AI đang gặp sự cố, vui lòng thử lại sau";
            String code = "AI_ERROR";
            try {
                JsonNode err = json.readTree(e.getResponseBodyAsByteArray());
                JsonNode detail = err.has("detail") && err.get("detail").isObject() ? err.get("detail") : err;
                if (detail.hasNonNull("message")) message = detail.get("message").asText();
                if (detail.hasNonNull("code")) code = "AI_" + detail.get("code").asText();
            } catch (Exception ignored) {
                // giữ thông điệp mặc định
            }
            log.warn("AI service trả lỗi {}: {}", e.getStatusCode().value(), message);
            HttpStatus status = switch (e.getStatusCode().value()) {
                case 429 -> HttpStatus.TOO_MANY_REQUESTS;
                case 422 -> HttpStatus.UNPROCESSABLE_ENTITY;
                default -> HttpStatus.BAD_GATEWAY;
            };
            throw new ApiException(status, code, message);
        } catch (ResourceAccessException e) {
            log.warn("Không kết nối được AI service: {}", e.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI_UNAVAILABLE", "Chưa kết nối được dịch vụ AI");
        }
    }
}
