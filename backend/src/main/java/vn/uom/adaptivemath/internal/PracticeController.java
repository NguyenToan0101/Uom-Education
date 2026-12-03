package vn.uom.adaptivemath.internal;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.uom.shared.security.CurrentUser;

import java.util.UUID;

@RestController
@RequestMapping("/api/student/practice")
@PreAuthorize("hasRole('STUDENT')")
class PracticeController {
    private final PracticeService service;

    PracticeController(PracticeService service) {
        this.service = service;
    }

    @GetMapping("/skills")
    PracticeService.SkillMenu skills() {
        return service.menu(CurrentUser.get().id());
    }

    @PostMapping("/sessions")
    PracticeService.SessionView start(@Valid @RequestBody(required = false) PracticeService.StartRequest req) {
        return service.start(CurrentUser.get().id(), req);
    }

    @GetMapping("/sessions/{id}")
    PracticeService.SessionView current(@PathVariable UUID id) {
        return service.current(CurrentUser.get().id(), id);
    }

    @PostMapping("/sessions/{id}/answers")
    PracticeService.Feedback answer(@PathVariable UUID id, @Valid @RequestBody PracticeService.AnswerRequest req) {
        return service.answer(CurrentUser.get().id(), id, req);
    }

    @PostMapping("/sessions/{id}/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void end(@PathVariable UUID id) {
        service.end(CurrentUser.get().id(), id);
    }
}
