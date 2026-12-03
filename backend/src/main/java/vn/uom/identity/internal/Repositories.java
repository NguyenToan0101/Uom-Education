package vn.uom.identity.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SchoolRepository extends JpaRepository<School, UUID> {
    Optional<School> findByCode(String code);
}

interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {
    Optional<UserAccount> findByEmail(String email);

    @Query("select u from UserAccount u join u.roles r where u.schoolId = ?1 and r = ?2 and u.status = 'ACTIVE' order by u.displayName")
    List<UserAccount> findBySchoolAndRole(UUID schoolId, vn.uom.shared.security.Role role);
}

interface SchoolClassRepository extends JpaRepository<SchoolClass, UUID> {
    Optional<SchoolClass> findByClassCode(String classCode);
    boolean existsByClassCode(String classCode);

    List<SchoolClass> findBySchoolIdOrderByGradeLevelAscNameAsc(UUID schoolId);

    @Query("select c from SchoolClass c where c.id in (select ct.classId from ClassTeacher ct where ct.teacherId = ?1) order by c.gradeLevel, c.name")
    List<SchoolClass> findTaughtBy(UUID teacherId);
}

interface ClassTeacherRepository extends JpaRepository<ClassTeacher, ClassTeacher.Key> {
    boolean existsByClassIdAndTeacherId(UUID classId, UUID teacherId);

    @Query("select ct.teacherId from ClassTeacher ct where ct.classId = ?1")
    List<UUID> teacherIdsOf(UUID classId);
}

interface StudentRepository extends JpaRepository<Student, UUID> {
    @Query("select s from Student s where s.classId = ?1 and s.deletedAt is null and s.status = 'ACTIVE' order by s.givenName")
    List<Student> findActiveByClass(UUID classId);

    Optional<Student> findByQrTokenHash(String qrTokenHash);

    long countByClassIdAndDeletedAtIsNull(UUID classId);
}

interface ParentStudentRepository extends JpaRepository<ParentStudent, ParentStudent.Key> {
    boolean existsByParentIdAndStudentId(UUID parentId, UUID studentId);
    List<ParentStudent> findByParentId(UUID parentId);
    List<ParentStudent> findByStudentId(UUID studentId);
}

interface ParentalConsentRepository extends JpaRepository<ParentalConsent, UUID> {
    @Query("select c from ParentalConsent c where c.studentId = ?1 and c.parentId = ?2 and c.revokedAt is null")
    Optional<ParentalConsent> findActive(UUID studentId, UUID parentId);
}

interface DataDeletionRequestRepository extends JpaRepository<DataDeletionRequest, UUID> {
}
