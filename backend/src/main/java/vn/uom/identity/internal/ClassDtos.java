package vn.uom.identity.internal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

final class ClassDtos {
    private ClassDtos() {}

    record ClassSummary(UUID id, String name, int gradeLevel, String schoolYear, String classCode, long studentCount) {}

    record CreateClassRequest(@NotBlank @Size(max = 20) String name,
                              @Min(1) @Max(5) int gradeLevel,
                              @NotBlank @Pattern(regexp = "\\d{4}-\\d{4}") String schoolYear,
                              UUID homeroomTeacherId) {}

    record AddStudentRequest(@NotBlank @Size(max = 120) String fullName,
                             @NotBlank @Size(max = 60) String givenName,
                             @Size(max = 32) String avatar) {}

    /** Chỉ giáo viên lớp / quản trị trường thấy: có họ tên đầy đủ và mật khẩu hình để nhắc học sinh. */
    record StudentDetail(UUID id, String givenName, String fullName, String avatar, List<String> pictureAnimals) {}

    record IssueCardsRequest(List<UUID> studentIds) {}

    record LinkParentRequest(@NotBlank @jakarta.validation.constraints.Email @Size(max = 254) String email,
                             @NotBlank @Size(max = 120) String displayName) {}

    /** temporaryPassword chỉ có khi vừa tạo tài khoản mới – giáo viên chuyển cho phụ huynh, phụ huynh đổi sau. */
    record LinkedParent(UUID parentId, String email, String displayName, String temporaryPassword) {}

    record TeacherOption(UUID id, String displayName, String email) {}

    record AssignTeacherRequest(@jakarta.validation.constraints.NotNull UUID teacherId, boolean homeroom) {}

    /** Dữ liệu in thẻ đăng nhập. qrToken chỉ xuất hiện MỘT lần; in lại = phát hành thẻ mới, thẻ cũ hết hiệu lực. */
    record LoginCard(UUID studentId, String givenName, String fullName, String className, String classCode,
                     List<String> pictureAnimals, String qrToken) {}
}
