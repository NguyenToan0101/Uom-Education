package vn.uom.identity.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.CurrentUser;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Hồ sơ của người đang đăng nhập (học sinh hoặc người lớn) và đổi mật khẩu người lớn. */
@RestController
@RequestMapping("/api/me")
class MeController {
    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final UserAccountRepository users;
    private final PasswordEncoder encoder;

    MeController(StudentRepository students, SchoolClassRepository classes, UserAccountRepository users,
                 PasswordEncoder encoder) {
        this.students = students;
        this.classes = classes;
        this.users = users;
        this.encoder = encoder;
    }

    record Me(String kind, UUID id, String displayName, Set<String> roles, String avatar, Integer gradeLevel,
              String className, UUID classId) {}

    record ChangePassword(@NotBlank String currentPassword, @NotBlank @Size(min = 8, max = 100) String newPassword) {}

    @GetMapping
    @Transactional(readOnly = true)
    Me me() {
        AuthPrincipal p = CurrentUser.get();
        if (p.isStudent()) {
            Student s = students.findById(p.id()).filter(Student::isActive).orElseThrow(() -> ApiException.notFound("học sinh"));
            SchoolClass c = classes.findById(s.getClassId()).orElseThrow();
            return new Me("STUDENT", s.getId(), s.getGivenName(), Set.of("STUDENT"), s.getAvatar(), c.getGradeLevel(),
                    c.getName(), c.getId());
        }
        UserAccount u = users.findById(p.id()).filter(UserAccount::isActive).orElseThrow(() -> ApiException.notFound("tài khoản"));
        return new Me("USER", u.getId(), u.getDisplayName(),
                u.getRoles().stream().map(Enum::name).collect(Collectors.toSet()), null, null, null, null);
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void changePassword(@Valid @RequestBody ChangePassword req) {
        AuthPrincipal p = CurrentUser.get();
        if (p.isStudent()) throw ApiException.forbidden();
        UserAccount u = users.findById(p.id()).orElseThrow(() -> ApiException.notFound("tài khoản"));
        if (!encoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("WRONG_PASSWORD", "Mật khẩu hiện tại không đúng");
        }
        u.setPasswordHash(encoder.encode(req.newPassword()));
    }
}
