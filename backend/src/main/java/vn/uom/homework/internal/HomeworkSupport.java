package vn.uom.homework.internal;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import vn.uom.questionbank.Answer;
import vn.uom.questionbank.QuestionBank;
import vn.uom.questionbank.QuestionView;
import vn.uom.shared.api.ApiException;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Đọc/ghi JSON bài làm + nạp câu hỏi của bài – dùng chung cho phía giáo viên và học sinh. */
@Component
class HomeworkSupport {
    private static final TypeReference<LinkedHashMap<String, Answer>> ANSWERS = new TypeReference<>() {};
    private static final TypeReference<LinkedHashMap<String, HomeworkGrading.ItemResult>> RESULTS = new TypeReference<>() {};

    private final ObjectMapper json;
    private final QuestionBank questions;
    private final HomeworkItemRepository items;

    HomeworkSupport(ObjectMapper json, QuestionBank questions, HomeworkItemRepository items) {
        this.json = json;
        this.questions = questions;
        this.items = items;
    }

    Map<String, Answer> answers(HomeworkAttempt a) {
        return read(a.answers, ANSWERS);
    }

    void setAnswers(HomeworkAttempt a, Map<String, Answer> answers) {
        // writerFor: giữ thuộc tính "type" của Answer (đa hình) khi ghi Map.
        try {
            a.answers = json.writerFor(ANSWERS).writeValueAsString(answers);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    Map<String, HomeworkGrading.ItemResult> results(HomeworkAttempt a) {
        return a.results == null ? new LinkedHashMap<>() : read(a.results, RESULTS);
    }

    void setResults(HomeworkAttempt a, Map<String, HomeworkGrading.ItemResult> results) {
        a.results = write(results);
    }

    record Loaded(List<HomeworkItem> items, Map<UUID, QuestionView> questions) {
        List<HomeworkGrading.ItemSpec> specs() {
            return items.stream().map(i -> new HomeworkGrading.ItemSpec(i.questionId, questions.get(i.questionId).body(), i.points))
                    .toList();
        }

        boolean contains(UUID questionId) {
            return questions.containsKey(questionId);
        }
    }

    Loaded load(UUID homeworkId) {
        List<HomeworkItem> list = items.findByHomeworkIdOrderByPosition(homeworkId);
        Map<UUID, QuestionView> qs = questions.findAll(list.stream().map(i -> i.questionId).toList()).stream()
                .collect(Collectors.toMap(QuestionView::id, Function.identity()));
        if (qs.size() != list.stream().map(i -> i.questionId).distinct().count()) {
            throw ApiException.badRequest("QUESTION_MISSING", "Một số câu hỏi của bài không còn tồn tại");
        }
        return new Loaded(list, qs);
    }

    private <T> T read(String s, TypeReference<T> type) {
        try {
            return json.readValue(s, type);
        } catch (Exception e) {
            throw new IllegalStateException("JSON bài làm hỏng", e);
        }
    }

    private String write(Object o) {
        try {
            return json.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
