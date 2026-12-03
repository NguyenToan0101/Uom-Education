package vn.uom.ai;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Cổng gọi AI service (FastAPI). Mọi dữ liệu gửi đi phải ĐÃ ẨN DANH: không tên, không mã học sinh.
 * Lỗi được chuyển thành ApiException (502 / 429) với thông điệp tiếng Việt.
 */
public interface AiClient {

    record SkillInfo(String code, String description) {}

    record SuggestQuestions(String schoolId, String subjectCode, String subjectName, int gradeLevel, String bookSeries,
                            String topicTitle, String lessonTitle, List<SkillInfo> skills, List<String> questionTypes,
                            int count, List<String> levels, String contextText, List<String> avoidStems, int variation) {}

    record RubricItem(String criterion, double points, String guidance) {}

    record GradeEssay(String schoolId, String subjectName, int gradeLevel, String stem, String sampleAnswer,
                      List<RubricItem> rubric, String studentAnswer) {}

    record CriterionScore(String criterion, double score, double maxPoints, String comment) {}

    record EssaySuggestion(List<CriterionScore> criteria, double total, double maxTotal, String feedbackForStudent,
                           String confidence, String model) {}

    /** @return JSON {questions:[{type, level, skill_code, body, explanation, warnings, verification}], template, model, cached} */
    JsonNode suggestQuestions(SuggestQuestions request);

    EssaySuggestion gradeEssay(GradeEssay request);

    /** Âm thanh bài đọc → kết quả từng tiếng (JSON của /reading/assess). */
    JsonNode assessReading(byte[] audio, String contentType, String referenceText, Integer durationMs, String schoolId);
}
