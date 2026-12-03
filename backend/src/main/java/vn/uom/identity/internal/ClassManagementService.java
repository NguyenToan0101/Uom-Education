package vn.uom.identity.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.identity.AccessPolicy;
import vn.uom.identity.internal.ClassDtos.*;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.Role;

import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
class ClassManagementService {
    static final List<String> DEFAULT_AVATARS = List.of("sun", "moon", "star", "cloud", "flower", "tree",
            "rocket", "kite", "ball", "boat", "apple", "rainbow");

    private final SchoolClassRepository classes;
    private final ClassTeacherRepository classTeachers;
    private final StudentRepository students;
    private final UserAccountRepository users;
    private final AccessPolicy access;
    private final LoginAttemptGuard guard;
    private final ParentStudentRepository parentLinks;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    ClassManagementService(SchoolClassRepository classes, ClassTeacherRepository classTeachers, StudentRepository students,
                           UserAccountRepository users, AccessPolicy access, LoginAttemptGuard guard,
                           ParentStudentRepository parentLinks,
                           org.springframework.security.crypto.password.PasswordEncoder passwordEncoder) {
        this.parentLinks = parentLinks;
        this.passwordEncoder = passwordEncoder;
        this.classes = classes;
        this.classTeachers = classTeachers;
        this.students = students;
        this.users = users;
        this.access = access;
        this.guard = guard;
    }

    @Transactional(readOnly = true)
    List<ClassSummary> myClasses(AuthPrincipal p) {
        return classes.findTaughtBy(p.id()).stream().map(this::summary).toList();
    }

    ClassSummary createClass(AuthPrincipal p, CreateClassRequest req) {
        if (!p.has(Role.SCHOOL_ADMIN) || p.schoolId() == null) throw ApiException.forbidden();
        SchoolClass c = classes.save(new SchoolClass(p.schoolId(), req.name().trim(), req.gradeLevel(),
                req.schoolYear(), uniqueClassCode()));
        if (req.homeroomTeacherId() != null) {
            UserAccount t = users.findById(req.homeroomTeacherId())
                    .filter(u -> p.schoolId().equals(u.getSchoolId()) && u.getRoles().contains(Role.TEACHER))
                    .orElseThrow(() -> ApiException.badRequest("TEACHER_NOT_FOUND", "Giáo viên không thuộc trường"));
            classTeachers.save(new ClassTeacher(c.getId(), t.getId(), true));
        }
        return summary(c);
    }

    @Transactional(readOnly = true)
    ClassSummary get(AuthPrincipal p, UUID classId) {
        access.requireCanManageClass(p, classId);
        return summary(classes.findById(classId).orElseThrow(() -> ApiException.notFound("lớp")));
    }

    @Transactional(readOnly = true)
    List<TeacherOption> schoolTeachers(AuthPrincipal p) {
        return users.findBySchoolAndRole(p.schoolId(), Role.TEACHER).stream()
                .map(u -> new TeacherOption(u.getId(), u.getDisplayName(), u.getEmail())).toList();
    }

    @Transactional(readOnly = true)
    List<ClassSummary> schoolClasses(AuthPrincipal p) {
        return classes.findBySchoolIdOrderByGradeLevelAscNameAsc(p.schoolId()).stream().map(this::summary).toList();
    }

    void assignTeacher(AuthPrincipal p, UUID classId, AssignTeacherRequest req) {
        access.requireCanManageClass(p, classId);
        UserAccount t = users.findById(req.teacherId())
                .filter(u -> p.schoolId() != null && p.schoolId().equals(u.getSchoolId()) && u.getRoles().contains(Role.TEACHER))
                .orElseThrow(() -> ApiException.badRequest("TEACHER_NOT_FOUND", "Giáo viên không thuộc trường"));
        if (!classTeachers.existsByClassIdAndTeacherId(classId, t.getId())) {
            classTeachers.save(new ClassTeacher(classId, t.getId(), req.homeroom()));
        }
    }

    /**
     * Liên kết phụ huynh với học sinh. Email đã có tài khoản → thêm vai trò PARENT (nếu cần) và liên kết;
     * chưa có → tạo tài khoản với mật khẩu tạm (trả về đúng một lần). Phụ huynh vẫn phải tự bấm đồng ý điều khoản
     * trước khi xem được dữ liệu của con.
     */
    LinkedParent linkParent(AuthPrincipal p, UUID classId, UUID studentId, LinkParentRequest req) {
        Student s = studentInClass(p, classId, studentId);
        String email = req.email().trim().toLowerCase();
        UserAccount parent = users.findByEmail(email).orElse(null);
        String tempPassword = null;
        if (parent == null) {
            tempPassword = Codes.newTemporaryPassword(random);
            parent = users.save(new UserAccount(s.getSchoolId(), email, passwordEncoder.encode(tempPassword),
                    req.displayName().trim(), java.util.EnumSet.of(Role.PARENT)));
        } else {
            if (!parent.isActive()) throw ApiException.badRequest("ACCOUNT_DISABLED", "Tài khoản này đã bị khóa");
            parent.addRole(Role.PARENT);
        }
        if (!parentLinks.existsByParentIdAndStudentId(parent.getId(), s.getId())) {
            parentLinks.save(new ParentStudent(parent.getId(), s.getId()));
        }
        return new LinkedParent(parent.getId(), parent.getEmail(), parent.getDisplayName(), tempPassword);
    }

    @Transactional(readOnly = true)
    List<StudentDetail> students(AuthPrincipal p, UUID classId) {
        access.requireCanManageClass(p, classId);
        return students.findActiveByClass(classId).stream().map(ClassManagementService::detail).toList();
    }

    StudentDetail addStudent(AuthPrincipal p, UUID classId, AddStudentRequest req) {
        access.requireCanManageClass(p, classId);
        SchoolClass c = classes.findById(classId).orElseThrow(() -> ApiException.notFound("lớp"));
        String avatar = req.avatar() != null && !req.avatar().isBlank() ? req.avatar()
                : DEFAULT_AVATARS.get(random.nextInt(DEFAULT_AVATARS.size()));
        Student s = students.save(new Student(c.getSchoolId(), c.getId(), req.givenName().trim(),
                req.fullName().trim(), avatar, PicturePassword.random(random)));
        return detail(s);
    }

    StudentDetail resetPicturePassword(AuthPrincipal p, UUID classId, UUID studentId) {
        Student s = studentInClass(p, classId, studentId);
        s.setPicturePassword(PicturePassword.random(random));
        guard.reset("student:" + s.getId());
        return detail(s);
    }

    void unlock(AuthPrincipal p, UUID classId, UUID studentId) {
        Student s = studentInClass(p, classId, studentId);
        guard.reset("student:" + s.getId());
    }

    /** Phát hành thẻ QR mới cho học sinh được chọn (hoặc cả lớp nếu danh sách rỗng). */
    List<LoginCard> issueLoginCards(AuthPrincipal p, UUID classId, IssueCardsRequest req) {
        access.requireCanManageClass(p, classId);
        SchoolClass c = classes.findById(classId).orElseThrow(() -> ApiException.notFound("lớp"));
        List<Student> targets = students.findActiveByClass(classId).stream()
                .filter(s -> req == null || req.studentIds() == null || req.studentIds().isEmpty()
                        || req.studentIds().contains(s.getId()))
                .toList();
        return targets.stream().map(s -> {
            String token = Codes.newQrToken(random);
            s.setQrTokenHash(Codes.sha256Hex(token));
            return new LoginCard(s.getId(), s.getGivenName(), s.getFullName(), c.getName(), c.getClassCode(),
                    s.getPicturePassword().names(), token);
        }).toList();
    }

    private Student studentInClass(AuthPrincipal p, UUID classId, UUID studentId) {
        access.requireCanManageClass(p, classId);
        return students.findById(studentId).filter(s -> s.getClassId().equals(classId) && s.isActive())
                .orElseThrow(() -> ApiException.notFound("học sinh"));
    }

    private String uniqueClassCode() {
        for (int i = 0; i < 20; i++) {
            String code = Codes.newClassCode(random);
            if (!classes.existsByClassCode(code)) return code;
        }
        throw new IllegalStateException("Không sinh được mã lớp duy nhất");
    }

    private ClassSummary summary(SchoolClass c) {
        return new ClassSummary(c.getId(), c.getName(), c.getGradeLevel(), c.getSchoolYear(), c.getClassCode(),
                students.countByClassIdAndDeletedAtIsNull(c.getId()));
    }

    private static StudentDetail detail(Student s) {
        return new StudentDetail(s.getId(), s.getGivenName(), s.getFullName(), s.getAvatar(), s.getPicturePassword().names());
    }
}
