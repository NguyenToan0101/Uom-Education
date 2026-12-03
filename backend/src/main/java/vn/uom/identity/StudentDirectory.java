package vn.uom.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** API công khai của module identity để tra cứu học sinh. */
public interface StudentDirectory {

    Optional<StudentRef> find(UUID studentId);

    List<StudentRef> studentsOfClass(UUID classId);

    /** Phụ huynh đã liên kết VÀ còn hiệu lực đồng ý xử lý dữ liệu. */
    List<AdultContact> consentingParentsOf(UUID studentId);

    /** Có ít nhất một phụ huynh đang đồng ý – điều kiện trước khi gửi bài làm/giọng đọc của học sinh tới AI. */
    boolean hasParentalConsent(UUID studentId);

    Optional<ClassRef> findClass(UUID classId);

    Optional<ClassRef> findClassByCode(String classCode);

    /** Giáo viên được phân công lớp (để gửi thông báo). */
    List<AdultContact> teachersOf(UUID classId);
}
