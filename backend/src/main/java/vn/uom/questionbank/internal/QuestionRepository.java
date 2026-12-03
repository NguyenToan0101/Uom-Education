package vn.uom.questionbank.internal;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import vn.uom.questionbank.CognitiveLevel;
import vn.uom.questionbank.QuestionType;

import java.util.List;
import java.util.UUID;

interface QuestionRepository extends JpaRepository<Question, UUID> {

    /** Câu nhìn thấy được với một trường: kho chung (school_id null) + của trường. */
    @Query("""
            select distinct q from Question q left join q.skillIds s
            where (q.schoolId is null or q.schoolId = :schoolId)
              and q.status <> vn.uom.questionbank.internal.Question.Status.ARCHIVED
              and (:status is null or q.status = :status)
              and (:lessonId is null or q.lessonId = :lessonId)
              and (:skillId is null or s = :skillId)
              and (:type is null or q.type = :type)
              and (:level is null or q.level = :level)
            order by q.createdAt desc""")
    List<Question> search(UUID schoolId, UUID lessonId, UUID skillId, QuestionType type, CognitiveLevel level,
                          Question.Status status, Pageable page);

    @Query("""
            select q from Question q join q.skillIds s
            where s = :skillId and q.status = vn.uom.questionbank.internal.Question.Status.APPROVED
              and (q.schoolId is null or q.schoolId = :schoolId)""")
    List<Question> approvedBySkill(UUID skillId, UUID schoolId, Pageable page);

    @Query("""
            select s, count(distinct q) from Question q join q.skillIds s
            where s in :skillIds and q.status = vn.uom.questionbank.internal.Question.Status.APPROVED
              and (q.schoolId is null or q.schoolId = :schoolId)
            group by s""")
    List<Object[]> approvedCountBySkills(java.util.Collection<UUID> skillIds, UUID schoolId);

    @Query("""
            select q from Question q where q.lessonId = :lessonId and (q.schoolId is null or q.schoolId = :schoolId)
              and q.status <> vn.uom.questionbank.internal.Question.Status.ARCHIVED""")
    List<Question> byLesson(UUID lessonId, UUID schoolId, Pageable page);

    @Modifying
    @Query(value = """
            update question set usage_count = usage_count + 1, observed_attempts = observed_attempts + 1,
                   observed_correct = observed_correct + case when :correct then 1 else 0 end
            where id = :id""", nativeQuery = true)
    void incrementUsage(UUID id, boolean correct);
}
