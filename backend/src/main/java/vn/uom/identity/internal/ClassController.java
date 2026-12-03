package vn.uom.identity.internal;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.uom.identity.internal.ClassDtos.*;
import vn.uom.shared.security.CurrentUser;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/classes")
@PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN')")
class ClassController {
    private final ClassManagementService service;

    ClassController(ClassManagementService service) {
        this.service = service;
    }

    @GetMapping("/mine")
    List<ClassSummary> mine() {
        return service.myClasses(CurrentUser.get());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    ClassSummary create(@Valid @RequestBody CreateClassRequest req) {
        return service.createClass(CurrentUser.get(), req);
    }

    @GetMapping("/{classId}")
    ClassSummary get(@PathVariable UUID classId) {
        return service.get(CurrentUser.get(), classId);
    }

    @GetMapping("/school-teachers")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    List<TeacherOption> schoolTeachers() {
        return service.schoolTeachers(CurrentUser.get());
    }

    @GetMapping("/school")
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    List<ClassSummary> schoolClasses() {
        return service.schoolClasses(CurrentUser.get());
    }

    @PostMapping("/{classId}/teachers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SCHOOL_ADMIN')")
    void assignTeacher(@PathVariable UUID classId, @Valid @RequestBody AssignTeacherRequest req) {
        service.assignTeacher(CurrentUser.get(), classId, req);
    }

    @PostMapping("/{classId}/students/{studentId}/parents")
    @ResponseStatus(HttpStatus.CREATED)
    LinkedParent linkParent(@PathVariable UUID classId, @PathVariable UUID studentId,
                            @Valid @RequestBody LinkParentRequest req) {
        return service.linkParent(CurrentUser.get(), classId, studentId, req);
    }

    @GetMapping("/{classId}/students")
    List<StudentDetail> students(@PathVariable UUID classId) {
        return service.students(CurrentUser.get(), classId);
    }

    @PostMapping("/{classId}/students")
    @ResponseStatus(HttpStatus.CREATED)
    StudentDetail addStudent(@PathVariable UUID classId, @Valid @RequestBody AddStudentRequest req) {
        return service.addStudent(CurrentUser.get(), classId, req);
    }

    @PostMapping("/{classId}/students/{studentId}/picture-password/reset")
    StudentDetail resetPicturePassword(@PathVariable UUID classId, @PathVariable UUID studentId) {
        return service.resetPicturePassword(CurrentUser.get(), classId, studentId);
    }

    @PostMapping("/{classId}/students/{studentId}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlock(@PathVariable UUID classId, @PathVariable UUID studentId) {
        service.unlock(CurrentUser.get(), classId, studentId);
    }

    @PostMapping("/{classId}/login-cards")
    List<LoginCard> issueLoginCards(@PathVariable UUID classId, @RequestBody(required = false) IssueCardsRequest req) {
        return service.issueLoginCards(CurrentUser.get(), classId, req);
    }
}
