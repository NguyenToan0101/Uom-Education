package vn.uom.content;

import java.util.UUID;

/** Kỹ năng = yêu cầu cần đạt của CT GDPT 2018 (gắn môn + lớp, không gắn bộ sách). */
public record SkillRef(UUID id, String code, String subjectCode, int gradeLevel, String strand, String description) {}
