package vn.uom.identity.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.identity.AccessPolicy;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.Role;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
class AccessPolicyImpl implements AccessPolicy {
    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final ClassTeacherRepository classTeachers;
    private final ParentStudentRepository parentLinks;
    private final ParentalConsentRepository consents;

    AccessPolicyImpl(StudentRepository students, SchoolClassRepository classes, ClassTeacherRepository classTeachers,
                     ParentStudentRepository parentLinks, ParentalConsentRepository consents) {
        this.students = students;
        this.classes = classes;
        this.classTeachers = classTeachers;
        this.parentLinks = parentLinks;
        this.consents = consents;
    }

    @Override
    public boolean canViewStudent(AuthPrincipal p, UUID studentId) {
        if (p.isStudent()) {
            return p.id().equals(studentId);
        }
        Student s = students.findById(studentId).orElse(null);
        if (s == null) return false;
        // Một người có thể có nhiều vai trò (vd vừa là GV vừa là PH): chỉ cần một vai trò cho phép.
        if ((p.has(Role.TEACHER) || p.has(Role.HEAD_TEACHER))
                && classTeachers.existsByClassIdAndTeacherId(s.getClassId(), p.id())) {
            return true;
        }
        if (p.has(Role.PARENT) && parentLinks.existsByParentIdAndStudentId(p.id(), studentId)
                && consents.findActive(studentId, p.id()).isPresent()) {
            return true;
        }
        // SYSTEM_ADMIN cố ý KHÔNG được xem dữ liệu học sinh (thu thập/tiếp cận tối thiểu).
        return p.has(Role.SCHOOL_ADMIN) && s.getSchoolId().equals(p.schoolId());
    }

    @Override
    public boolean isParentOf(AuthPrincipal p, UUID studentId) {
        return !p.isStudent() && p.has(Role.PARENT) && parentLinks.existsByParentIdAndStudentId(p.id(), studentId);
    }

    @Override
    public boolean canManageClass(AuthPrincipal p, UUID classId) {
        if (p.isStudent()) return false;
        if ((p.has(Role.TEACHER) || p.has(Role.HEAD_TEACHER))
                && classTeachers.existsByClassIdAndTeacherId(classId, p.id())) {
            return true;
        }
        return p.has(Role.SCHOOL_ADMIN) && classes.findById(classId)
                .map(c -> c.getSchoolId().equals(p.schoolId())).orElse(false);
    }
}
