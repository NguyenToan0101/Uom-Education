package vn.uom.identity;

import vn.uom.shared.security.AuthPrincipal;

import java.util.UUID;

/**
 * Phân quyền theo dữ liệu (không chỉ theo vai trò): giáo viên chỉ thấy lớp mình,
 * phụ huynh chỉ thấy con mình (khi đã đồng ý), học sinh chỉ thấy chính mình.
 */
public interface AccessPolicy {

    boolean canViewStudent(AuthPrincipal principal, UUID studentId);

    /** Giáo viên được phân công lớp, hoặc quản trị trường của lớp. */
    boolean canManageClass(AuthPrincipal principal, UUID classId);

    /** Phụ huynh đã liên kết với học sinh (không xét đồng ý) – dùng cho cài đặt của phụ huynh như giới hạn giờ dùng. */
    boolean isParentOf(AuthPrincipal principal, UUID studentId);

    default void requireCanViewStudent(AuthPrincipal principal, UUID studentId) {
        if (!canViewStudent(principal, studentId)) throw vn.uom.shared.api.ApiException.forbidden();
    }

    default void requireCanManageClass(AuthPrincipal principal, UUID classId) {
        if (!canManageClass(principal, classId)) throw vn.uom.shared.api.ApiException.forbidden();
    }
}
