package vn.uom.questionbank;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** API công khai của ngân hàng câu hỏi cho các phân hệ. */
public interface QuestionBank {

    Optional<QuestionView> find(UUID questionId);

    List<QuestionView> findAll(Collection<UUID> questionIds);

    /** Câu đã duyệt có gắn kỹ năng, của kho chung hoặc của trường. */
    List<QuestionView> approvedBySkill(UUID skillId, UUID schoolId, int limit);

    /** Số câu đã duyệt theo từng kỹ năng (kho chung + của trường). */
    Map<UUID, Long> approvedCountBySkills(Collection<UUID> skillIds, UUID schoolId);
}
