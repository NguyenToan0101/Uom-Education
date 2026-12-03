package vn.uom.identity.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.CurrentUser;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Phụ huynh: danh sách con, đồng ý / rút đồng ý xử lý dữ liệu, yêu cầu xóa dữ liệu. */
@RestController
@RequestMapping("/api/parent/children")
@PreAuthorize("hasRole('PARENT')")
class ParentController {
    /** Phiên bản điều khoản hiện hành; đổi điều khoản → tăng phiên bản → phụ huynh phải đồng ý lại. */
    static final String CURRENT_TERMS_VERSION = "2026-01";

    private final ParentStudentRepository links;
    private final ParentalConsentRepository consents;
    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final DataDeletionRequestRepository deletions;
    private final Clock clock;

    ParentController(ParentStudentRepository links, ParentalConsentRepository consents, StudentRepository students,
                     SchoolClassRepository classes, DataDeletionRequestRepository deletions, Clock clock) {
        this.links = links;
        this.consents = consents;
        this.students = students;
        this.classes = classes;
        this.deletions = deletions;
        this.clock = clock;
    }

    record Child(UUID studentId, String givenName, String className, boolean consentGiven, String requiredTermsVersion) {}

    record ConsentRequest(@NotBlank String termsVersion) {}

    record DeletionRequest(@Size(max = 1000) String reason) {}

    @GetMapping
    @Transactional(readOnly = true)
    List<Child> children() {
        UUID parentId = CurrentUser.get().id();
        return links.findByParentId(parentId).stream().flatMap(l -> students.findById(l.getStudentId()).stream())
                .filter(Student::isActive)
                .map(s -> new Child(s.getId(), s.getGivenName(),
                        classes.findById(s.getClassId()).map(SchoolClass::getName).orElse(""),
                        consents.findActive(s.getId(), parentId)
                                .filter(c -> CURRENT_TERMS_VERSION.equals(c.getTermsVersion())).isPresent(),
                        CURRENT_TERMS_VERSION))
                .toList();
    }

    @PostMapping("/{studentId}/consent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void grantConsent(@PathVariable UUID studentId, @Valid @RequestBody ConsentRequest req) {
        AuthPrincipal p = requireLinked(studentId);
        if (!CURRENT_TERMS_VERSION.equals(req.termsVersion())) {
            throw ApiException.badRequest("TERMS_OUTDATED", "Điều khoản đã được cập nhật, vui lòng đọc lại");
        }
        Instant now = clock.instant();
        consents.findActive(studentId, p.id()).ifPresent(c -> c.revoke(now));
        consents.save(new ParentalConsent(studentId, p.id(), req.termsVersion(), now));
    }

    @DeleteMapping("/{studentId}/consent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void revokeConsent(@PathVariable UUID studentId) {
        AuthPrincipal p = requireLinked(studentId);
        consents.findActive(studentId, p.id()).ifPresent(c -> c.revoke(clock.instant()));
    }

    @PostMapping("/{studentId}/deletion-request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    void requestDeletion(@PathVariable UUID studentId, @Valid @RequestBody(required = false) DeletionRequest req) {
        AuthPrincipal p = requireLinked(studentId);
        deletions.save(new DataDeletionRequest(studentId, p.id(), req == null ? null : req.reason(), clock.instant()));
    }

    private AuthPrincipal requireLinked(UUID studentId) {
        AuthPrincipal p = CurrentUser.get();
        if (!links.existsByParentIdAndStudentId(p.id(), studentId)) throw ApiException.forbidden();
        return p;
    }
}
