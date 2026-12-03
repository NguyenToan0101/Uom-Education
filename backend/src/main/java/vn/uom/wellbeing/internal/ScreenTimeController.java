package vn.uom.wellbeing.internal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.uom.identity.AccessPolicy;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.CurrentUser;
import vn.uom.wellbeing.ScreenTime;

import java.util.List;
import java.util.UUID;

@RestController
class ScreenTimeController {
    private final ScreenTimeService service;
    private final AccessPolicy access;

    ScreenTimeController(ScreenTimeService service, AccessPolicy access) {
        this.service = service;
        this.access = access;
    }

    record LimitRequest(@Min(5) @Max(600) Integer dailyMinutes) {}

    record ScreenTimeView(Integer dailyMinutes, ScreenTime.UsageToday today, List<ScreenTimeService.DayUsage> lastDays) {}

    /** Ứng dụng học sinh gọi mỗi 60 giây khi đang mở (tab đang hiển thị). */
    @PostMapping("/api/student/usage/heartbeat")
    @PreAuthorize("hasRole('STUDENT')")
    ScreenTime.UsageToday heartbeat() {
        return service.heartbeat(CurrentUser.get().id());
    }

    @GetMapping("/api/student/usage/today")
    @PreAuthorize("hasRole('STUDENT')")
    ScreenTime.UsageToday today() {
        return service.today(CurrentUser.get().id());
    }

    @GetMapping("/api/parent/children/{studentId}/screen-time")
    @PreAuthorize("hasRole('PARENT')")
    ScreenTimeView get(@PathVariable UUID studentId) {
        requireParent(studentId);
        return new ScreenTimeView(service.limitOf(studentId), service.today(studentId), service.lastDays(studentId, 7));
    }

    @PutMapping("/api/parent/children/{studentId}/screen-time")
    @PreAuthorize("hasRole('PARENT')")
    ScreenTimeView set(@PathVariable UUID studentId, @jakarta.validation.Valid @RequestBody LimitRequest req) {
        AuthPrincipal p = requireParent(studentId);
        service.setLimit(studentId, req.dailyMinutes(), p.id());
        return get(studentId);
    }

    private AuthPrincipal requireParent(UUID studentId) {
        AuthPrincipal p = CurrentUser.get();
        if (!access.isParentOf(p, studentId)) throw ApiException.forbidden();
        return p;
    }
}
