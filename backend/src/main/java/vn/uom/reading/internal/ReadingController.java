package vn.uom.reading.internal;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import vn.uom.shared.security.CurrentUser;

import java.util.List;
import java.util.UUID;

@RestController
class ReadingController {
    private final ReadingService service;

    ReadingController(ReadingService service) {
        this.service = service;
    }

    // ---- Học sinh ----

    @GetMapping("/api/student/reading/passages")
    @PreAuthorize("hasRole('STUDENT')")
    List<ReadingService.PassageCard> passages() {
        return service.passagesFor(CurrentUser.get().id());
    }

    @GetMapping("/api/student/reading/passages/{id}")
    @PreAuthorize("hasRole('STUDENT')")
    ReadingService.PassageView passage(@PathVariable UUID id) {
        return service.passage(CurrentUser.get().id(), id);
    }

    @PostMapping(value = "/api/student/reading/passages/{id}/attempts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('STUDENT')")
    ReadingService.AttemptView submit(@PathVariable UUID id, @RequestPart("audio") MultipartFile audio,
                                      @RequestParam(required = false) Integer durationMs) {
        return service.submit(CurrentUser.get().id(), id, audio, durationMs);
    }

    // ---- Chung (kiểm tra quyền theo dữ liệu) ----

    @GetMapping("/api/reading/attempts/{id}")
    ReadingService.AttemptView result(@PathVariable UUID id) {
        return service.result(CurrentUser.get(), id);
    }

    @GetMapping("/api/reading/attempts/{id}/audio")
    ResponseEntity<byte[]> audio(@PathVariable UUID id) {
        ReadingService.AudioFile f = service.audio(CurrentUser.get(), id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(f.contentType()))
                .header("Cache-Control", "private, no-store").body(f.data());
    }

    @GetMapping("/api/reading/students/{studentId}/attempts")
    List<ReadingService.AttemptView> ofStudent(@PathVariable UUID studentId) {
        return service.ofStudent(CurrentUser.get(), studentId);
    }

    // ---- Giáo viên ----

    @GetMapping("/api/reading/classes/{classId}/attempts")
    @PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN')")
    List<ReadingService.ClassAttemptRow> ofClass(@PathVariable UUID classId, @RequestParam(defaultValue = "14") int days) {
        return service.ofClass(CurrentUser.get(), classId, days);
    }

    @GetMapping("/api/reading/passages")
    @PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN','SYSTEM_ADMIN')")
    List<ReadingService.StaffPassage> listPassages() {
        return service.listForStaff(CurrentUser.get());
    }

    @PostMapping("/api/reading/passages")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN','SYSTEM_ADMIN')")
    ReadingService.PassageView create(@Valid @RequestBody ReadingService.CreatePassage req) {
        return service.create(CurrentUser.get(), req);
    }

    @PostMapping("/api/reading/passages/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN','SYSTEM_ADMIN')")
    void archive(@PathVariable UUID id) {
        service.archive(CurrentUser.get(), id);
    }
}
