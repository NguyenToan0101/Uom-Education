package vn.uom.shared.security;

public enum Role {
    STUDENT,
    TEACHER,
    /** Tổ trưởng chuyên môn: duyệt đề kiểm tra định kỳ. Thường đồng thời có vai trò TEACHER. */
    HEAD_TEACHER,
    PARENT,
    SCHOOL_ADMIN,
    /** Quản trị toàn hệ thống (kho nội dung chung, cấu hình AI). */
    SYSTEM_ADMIN
}
