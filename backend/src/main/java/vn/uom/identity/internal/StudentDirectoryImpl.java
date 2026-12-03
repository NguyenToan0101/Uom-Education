package vn.uom.identity.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.identity.AdultContact;
import vn.uom.identity.ClassRef;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class StudentDirectoryImpl implements StudentDirectory {
    private final StudentRepository students;
    private final SchoolClassRepository classes;
    private final ParentStudentRepository parentLinks;
    private final ParentalConsentRepository consents;
    private final UserAccountRepository users;
    private final ClassTeacherRepository classTeachers;

    StudentDirectoryImpl(StudentRepository students, SchoolClassRepository classes, ParentStudentRepository parentLinks,
                         ParentalConsentRepository consents, UserAccountRepository users,
                         ClassTeacherRepository classTeachers) {
        this.classTeachers = classTeachers;
        this.students = students;
        this.classes = classes;
        this.parentLinks = parentLinks;
        this.consents = consents;
        this.users = users;
    }

    @Override
    public Optional<StudentRef> find(UUID studentId) {
        return students.findById(studentId).filter(Student::isActive).map(s -> toRef(s,
                classes.findById(s.getClassId()).map(SchoolClass::getGradeLevel).orElse(0)));
    }

    @Override
    public List<StudentRef> studentsOfClass(UUID classId) {
        int grade = classes.findById(classId).map(SchoolClass::getGradeLevel).orElse(0);
        return students.findActiveByClass(classId).stream().map(s -> toRef(s, grade)).toList();
    }

    @Override
    public List<AdultContact> consentingParentsOf(UUID studentId) {
        return parentLinks.findByStudentId(studentId).stream()
                .filter(l -> consents.findActive(studentId, l.getParentId()).isPresent())
                .flatMap(l -> users.findById(l.getParentId()).stream())
                .filter(UserAccount::isActive)
                .map(u -> new AdultContact(u.getId(), u.getEmail(), u.getDisplayName()))
                .toList();
    }

    @Override
    public boolean hasParentalConsent(UUID studentId) {
        return parentLinks.findByStudentId(studentId).stream()
                .anyMatch(l -> consents.findActive(studentId, l.getParentId()).isPresent());
    }

    @Override
    public Optional<ClassRef> findClass(UUID classId) {
        return classes.findById(classId).map(c -> new ClassRef(c.getId(), c.getSchoolId(), c.getName(), c.getGradeLevel(),
                c.getSchoolYear()));
    }

    @Override
    public Optional<ClassRef> findClassByCode(String classCode) {
        return classes.findByClassCode(Codes.normalizeClassCode(classCode)).flatMap(c -> findClass(c.getId()));
    }

    @Override
    public List<AdultContact> teachersOf(UUID classId) {
        return users.findAllById(classTeachers.teacherIdsOf(classId)).stream().filter(UserAccount::isActive)
                .map(u -> new AdultContact(u.getId(), u.getEmail(), u.getDisplayName())).toList();
    }

    private static StudentRef toRef(Student s, int grade) {
        return new StudentRef(s.getId(), s.getSchoolId(), s.getClassId(), s.getGivenName(), s.getAvatar(), grade);
    }
}
