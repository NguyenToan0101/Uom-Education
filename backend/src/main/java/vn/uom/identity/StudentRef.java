package vn.uom.identity;

import java.util.UUID;

/** Thông tin tối thiểu về học sinh cho các module khác (không có họ tên đầy đủ). */
public record StudentRef(UUID id, UUID schoolId, UUID classId, String givenName, String avatar, int gradeLevel) {}
