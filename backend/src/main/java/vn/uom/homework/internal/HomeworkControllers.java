package vn.uom.homework.internal;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.uom.ai.AiClient;
import vn.uom.homework.HomeworkQueries;
import vn.uom.homework.internal.Dtos.*;
import vn.uom.questionbank.Answer;
import vn.uom.shared.security.CurrentUser;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/homework")
@PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN')")
class TeacherHomeworkController {
    private final HomeworkService service;

    TeacherHomeworkController(HomeworkService service) {
        this.service = service;
    }

    @GetMapping
    List<HomeworkSummary> list(@RequestParam UUID classId) {
        return service.listForClass(CurrentUser.get(), classId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    HomeworkDetail create(@Valid @RequestBody UpsertHomework req) {
        return service.create(CurrentUser.get(), req);
    }

    @GetMapping("/{id}")
    HomeworkDetail get(@PathVariable UUID id) {
        return service.detail(CurrentUser.get(), id);
    }

    @PutMapping("/{id}")
    HomeworkDetail update(@PathVariable UUID id, @Valid @RequestBody UpsertHomework req) {
        return service.update(CurrentUser.get(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(CurrentUser.get(), id);
    }

    @PostMapping("/{id}/assign")
    HomeworkDetail assign(@PathVariable UUID id) {
        return service.assign(CurrentUser.get(), id);
    }

    @PostMapping("/{id}/close")
    HomeworkDetail close(@PathVariable UUID id) {
        return service.close(CurrentUser.get(), id);
    }

    @PostMapping("/{id}/extend")
    HomeworkDetail extend(@PathVariable UUID id, @Valid @RequestBody ExtendDue req) {
        return service.extend(CurrentUser.get(), id, req);
    }

    @GetMapping("/{id}/attempts/{attemptId}")
    AttemptReview review(@PathVariable UUID id, @PathVariable UUID attemptId) {
        return service.review(CurrentUser.get(), id, attemptId);
    }

    @PostMapping("/{id}/attempts/{attemptId}/grades")
    AttemptReview grade(@PathVariable UUID id, @PathVariable UUID attemptId, @Valid @RequestBody GradeRequest req) {
        return service.grade(CurrentUser.get(), id, attemptId, req);
    }

    @PostMapping("/{id}/attempts/{attemptId}/questions/{questionId}/ai-grade")
    AiClient.EssaySuggestion aiGrade(@PathVariable UUID id, @PathVariable UUID attemptId, @PathVariable UUID questionId) {
        return service.aiSuggestGrade(CurrentUser.get(), id, attemptId, questionId);
    }
}

@RestController
@RequestMapping("/api/student/homework")
@PreAuthorize("hasRole('STUDENT')")
class StudentHomeworkController {
    private final StudentHomeworkService service;

    StudentHomeworkController(StudentHomeworkService service) {
        this.service = service;
    }

    @GetMapping
    List<HomeworkQueries.StudentHomework> mine() {
        return service.forStudent(CurrentUser.get().id());
    }

    @PostMapping("/{homeworkId}/attempts")
    AttemptSession start(@PathVariable UUID homeworkId) {
        return service.start(CurrentUser.get().id(), homeworkId);
    }

    @GetMapping("/{homeworkId}/results")
    List<AttemptResult> history(@PathVariable UUID homeworkId) {
        return service.history(CurrentUser.get().id(), homeworkId);
    }

    @GetMapping("/attempts/{attemptId}")
    AttemptSession resume(@PathVariable UUID attemptId) {
        return service.resume(CurrentUser.get().id(), attemptId);
    }

    @PutMapping("/attempts/{attemptId}/answers/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable UUID attemptId, @PathVariable UUID questionId, @RequestBody Answer answer) {
        service.saveAnswer(CurrentUser.get().id(), attemptId, questionId, answer);
    }

    @PostMapping("/attempts/{attemptId}/submit")
    AttemptResult submit(@PathVariable UUID attemptId, @Valid @RequestBody(required = false) SubmitRequest req) {
        return service.submit(CurrentUser.get().id(), attemptId, req);
    }

    @GetMapping("/attempts/{attemptId}/result")
    AttemptResult result(@PathVariable UUID attemptId) {
        return service.getResult(CurrentUser.get().id(), attemptId);
    }
}
