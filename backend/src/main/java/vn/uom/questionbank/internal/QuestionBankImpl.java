package vn.uom.questionbank.internal;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.questionbank.QuestionBank;
import vn.uom.questionbank.QuestionView;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class QuestionBankImpl implements QuestionBank {
    private final QuestionRepository repo;

    QuestionBankImpl(QuestionRepository repo) {
        this.repo = repo;
    }

    @Override
    public Optional<QuestionView> find(UUID questionId) {
        return repo.findById(questionId).map(Question::view);
    }

    @Override
    public List<QuestionView> findAll(Collection<UUID> questionIds) {
        return repo.findAllById(questionIds).stream().map(Question::view).toList();
    }

    @Override
    public java.util.Map<UUID, Long> approvedCountBySkills(Collection<UUID> skillIds, UUID schoolId) {
        java.util.Map<UUID, Long> out = new java.util.HashMap<>();
        if (skillIds.isEmpty()) return out;
        for (Object[] row : repo.approvedCountBySkills(skillIds, schoolId)) out.put((UUID) row[0], (Long) row[1]);
        return out;
    }

    @Override
    public List<QuestionView> approvedBySkill(UUID skillId, UUID schoolId, int limit) {
        return repo.approvedBySkill(skillId, schoolId, PageRequest.of(0, limit)).stream().map(Question::view).toList();
    }
}
