package vn.uom.dashboard.internal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.uom.shared.security.CurrentUser;

import java.util.UUID;

@RestController
@RequestMapping("/api/dashboard")
class DashboardController {
    private final DashboardService service;

    DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/classes/{classId}")
    @PreAuthorize("hasAnyRole('TEACHER','HEAD_TEACHER','SCHOOL_ADMIN')")
    DashboardService.ClassDashboard forClass(@PathVariable UUID classId, @RequestParam(defaultValue = "7") int days) {
        return service.forClass(CurrentUser.get(), classId, days);
    }

    /** Giáo viên lớp, phụ huynh (đã đồng ý), quản trị trường – kiểm tra bằng AccessPolicy. */
    @GetMapping("/students/{studentId}")
    DashboardService.StudentDashboard forStudent(@PathVariable UUID studentId, @RequestParam(defaultValue = "7") int days) {
        return service.forStudent(CurrentUser.get(), studentId, days);
    }
}
