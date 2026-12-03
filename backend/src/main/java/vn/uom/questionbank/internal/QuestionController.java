package vn.uom.questionbank.internal;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.uom.questionbank.*;
import vn.uom.shared.security.CurrentUser;

import java.util.List;
import java.util.UUID;

/** Quản lý ngân hàng câu hỏi – chỉ người lớn có vai trò dạy học/quản trị (bản trả về CÓ đáp án). */
@RestController
@RequestMapping("/api/questions")
@PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN','SYSTEM_ADMIN')")
class QuestionController {
    private final QuestionService service;

    QuestionController(QuestionService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    QuestionView create(@Valid @RequestBody QuestionService.UpsertQuestion req) {
        return service.create(CurrentUser.get(), req);
    }

    @PutMapping("/{id}")
    QuestionView update(@PathVariable UUID id, @Valid @RequestBody QuestionService.UpsertQuestion req) {
        return service.update(CurrentUser.get(), id, req);
    }

    @PostMapping("/{id}/approve")
    QuestionView approve(@PathVariable UUID id) {
        return service.approve(CurrentUser.get(), id);
    }

    @PostMapping("/{id}/archive")
    QuestionView archive(@PathVariable UUID id) {
        return service.archive(CurrentUser.get(), id);
    }

    @PostMapping("/ai-suggest")
    com.fasterxml.jackson.databind.JsonNode aiSuggest(@Valid @RequestBody QuestionService.AiSuggestRequest req) {
        return service.aiSuggest(CurrentUser.get(), req);
    }

    @PostMapping("/import")
    QuestionService.ImportResult importQuestions(@RequestBody List<QuestionService.@Valid ImportQuestion> items) {
        return service.importQuestions(CurrentUser.get(), items);
    }

    @GetMapping("/{id}")
    QuestionView get(@PathVariable UUID id) {
        return service.get(CurrentUser.get(), id);
    }

    @GetMapping
    List<QuestionView> search(@RequestParam(required = false) UUID lessonId,
                              @RequestParam(required = false) UUID skillId,
                              @RequestParam(required = false) QuestionType type,
                              @RequestParam(required = false) CognitiveLevel level,
                              @RequestParam(required = false) String status,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size) {
        return service.search(CurrentUser.get(), lessonId, skillId, type, level, status, page, size);
    }

    @PostMapping("/{id}/try")
    GradeResult tryAnswer(@PathVariable UUID id, @RequestBody Answer answer) {
        return service.tryAnswer(CurrentUser.get(), id, answer);
    }
}
