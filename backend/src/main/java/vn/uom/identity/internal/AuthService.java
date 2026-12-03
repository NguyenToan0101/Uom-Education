package vn.uom.identity.internal;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.identity.internal.AuthDtos.*;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.JwtTokenService;
import vn.uom.shared.security.Role;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
class AuthService {
    /** Giới hạn theo IP: một lớp ~35 em đăng nhập cùng lúc từ một mạng trường (NAT) vẫn lọt. */
    static final int ROSTER_PER_IP_PER_MINUTE = 120;
    static final int LOGIN_PER_IP_PER_MINUTE = 200;

    private final SchoolClassRepository classes;
    private final StudentRepository students;
    private final UserAccountRepository users;
    private final LoginAttemptGuard guard;
    private final JwtTokenService tokens;
    private final PasswordEncoder passwordEncoder;
    /** BCrypt của chuỗi ngẫu nhiên, chỉ để cân bằng thời gian khi email không tồn tại. */
    private final String dummyHash;

    AuthService(SchoolClassRepository classes, StudentRepository students, UserAccountRepository users,
                LoginAttemptGuard guard, JwtTokenService tokens, PasswordEncoder passwordEncoder) {
        this.classes = classes;
        this.students = students;
        this.users = users;
        this.guard = guard;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }

    List<AnimalOption> pictureSet() {
        return Arrays.stream(PicturePassword.Animal.values())
                .map(a -> new AnimalOption(a.name(), a.label)).toList();
    }

    /** Bước 1: mã lớp → danh sách tên gọi + hình đại diện (không lộ họ tên đầy đủ). */
    ClassRoster roster(String classCode, String clientIp) {
        guard.checkRate("roster:" + clientIp, ROSTER_PER_IP_PER_MINUTE);
        SchoolClass c = classByCode(classCode);
        List<RosterEntry> entries = students.findActiveByClass(c.getId()).stream()
                .map(s -> new RosterEntry(s.getId(), s.getGivenName(), s.getAvatar())).toList();
        return new ClassRoster(c.getName(), c.getGradeLevel(), entries);
    }

    /** Bước 2: chọn tên + 2 hình con vật theo thứ tự. */
    StudentLoginResponse pictureLogin(PictureLoginRequest req, String clientIp) {
        guard.checkRate("login:" + clientIp, LOGIN_PER_IP_PER_MINUTE);
        SchoolClass c = classByCode(req.classCode());
        Student s = students.findById(req.studentId())
                .filter(Student::isActive)
                // Học sinh phải thuộc đúng lớp của mã lớp đã nhập.
                .filter(st -> st.getClassId().equals(c.getId()))
                .orElseThrow(() -> ApiException.notFound("học sinh trong lớp này"));

        String accountKey = "student:" + s.getId();
        guard.ensureNotLocked(accountKey);

        PicturePassword attempt;
        try {
            attempt = PicturePassword.of(req.animals());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_PICTURE_PASSWORD", "Con hãy chọn 2 hình khác nhau nhé!");
        }
        if (!s.getPicturePassword().matches(attempt)) {
            int left = guard.recordFailure(accountKey);
            if (left == 0) guard.ensureNotLocked(accountKey);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "WRONG_PICTURE_PASSWORD", "Chưa đúng rồi, con thử lại nhé!");
        }
        guard.reset(accountKey);
        return studentToken(s, c);
    }

    /** Đăng nhập bằng thẻ QR do giáo viên in. */
    StudentLoginResponse qrLogin(QrLoginRequest req, String clientIp) {
        guard.checkRate("login:" + clientIp, LOGIN_PER_IP_PER_MINUTE);
        Student s = students.findByQrTokenHash(Codes.sha256Hex(req.token()))
                .filter(Student::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_QR",
                        "Thẻ đăng nhập không còn hiệu lực, con hãy nhờ thầy cô in thẻ mới nhé!"));
        SchoolClass c = classes.findById(s.getClassId()).orElseThrow();
        return studentToken(s, c);
    }

    AdultLoginResponse adultLogin(AdultLoginRequest req, String clientIp) {
        guard.checkRate("login:" + clientIp, LOGIN_PER_IP_PER_MINUTE);
        String email = req.email().trim().toLowerCase();
        String accountKey = "user:" + email;
        guard.ensureNotLocked(accountKey);
        UserAccount u = users.findByEmail(email).filter(UserAccount::isActive).orElse(null);
        // Luôn chạy BCrypt kể cả khi không có tài khoản, tránh dò email qua thời gian phản hồi.
        String hash = u != null ? u.getPasswordHash() : dummyHash;
        boolean ok = passwordEncoder.matches(req.password(), hash) && u != null;
        if (!ok) {
            guard.recordFailure(accountKey);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Email hoặc mật khẩu không đúng");
        }
        guard.reset(accountKey);
        var principal = new AuthPrincipal(u.getId(), AuthPrincipal.Kind.USER, u.getSchoolId(), EnumSet.copyOf(u.getRoles()));
        var t = tokens.issue(principal);
        return new AdultLoginResponse(t.accessToken(), t.expiresAt(), new AdultProfile(u.getId(), u.getDisplayName(),
                u.getRoles().stream().map(Enum::name).collect(Collectors.toSet())));
    }

    private StudentLoginResponse studentToken(Student s, SchoolClass c) {
        var principal = new AuthPrincipal(s.getId(), AuthPrincipal.Kind.STUDENT, s.getSchoolId(), EnumSet.of(Role.STUDENT));
        var t = tokens.issue(principal);
        return new StudentLoginResponse(t.accessToken(), t.expiresAt(),
                new StudentProfile(s.getId(), s.getGivenName(), s.getAvatar(), c.getGradeLevel(), c.getName()));
    }

    private SchoolClass classByCode(String code) {
        return classes.findByClassCode(Codes.normalizeClassCode(code))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CLASS_NOT_FOUND", "Mã lớp chưa đúng, con kiểm tra lại nhé!"));
    }

}
