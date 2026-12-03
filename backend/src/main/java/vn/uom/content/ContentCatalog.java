package vn.uom.content;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** API công khai của kho nội dung cho các module khác. */
public interface ContentCatalog {

    /** @return các id KHÔNG tồn tại (rỗng nếu tất cả hợp lệ). */
    Set<UUID> missingSkills(Collection<UUID> skillIds);

    Optional<SkillRef> skillByCode(String code);

    List<SkillRef> skills(Collection<UUID> skillIds);

    Optional<LessonRef> lesson(UUID lessonId);

    List<SkillRef> skillsOfLesson(UUID lessonId);

    List<LessonRef> lessonsWithSkill(UUID skillId);

    /** Kỹ năng (yêu cầu cần đạt) của một môn ở một lớp, theo mã. */
    List<SkillRef> skillsOf(String subjectCode, int gradeLevel);

    Optional<String> subjectName(String subjectCode);
}
