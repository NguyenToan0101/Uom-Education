package vn.uom.learning.internal;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface LearningEventRepository extends JpaRepository<LearningEvent, Long> {
    Optional<LearningEvent> findByIdempotencyKey(String key);

    @Query("select e from LearningEvent e where e.studentId = ?1 and e.occurredAt >= ?2 order by e.occurredAt desc")
    List<LearningEvent> recent(UUID studentId, Instant since, Pageable page);

    @Query(value = """
            select student_id, count(*) filter (where is_correct is not null),
                   count(*) filter (where is_correct), coalesce(sum(duration_ms), 0),
                   count(distinct cast(occurred_at at time zone :tz as date)), max(occurred_at)
            from learning_event
            where student_id in (:ids) and occurred_at >= :since and supersedes_id is null
            group by student_id""", nativeQuery = true)
    List<Object[]> activity(java.util.Collection<UUID> ids, Instant since, String tz);

    @Query(value = """
            select cast(occurred_at at time zone :tz as date) as d, count(*) filter (where is_correct is not null),
                   count(*) filter (where is_correct), coalesce(sum(duration_ms), 0)
            from learning_event
            where student_id = :id and occurred_at >= :since and supersedes_id is null
            group by d order by d""", nativeQuery = true)
    List<Object[]> daily(UUID id, Instant since, String tz);

    @Query(value = "select distinct student_id from learning_event where occurred_at >= ?1", nativeQuery = true)
    List<UUID> activeStudentsSince(Instant since);
}

interface SkillProgressRepository extends JpaRepository<SkillProgress, SkillProgress.Key> {

    /** Tạo dòng nếu chưa có (an toàn khi chạy song song). */
    @Modifying
    @Query(value = "insert into skill_progress (student_id, skill_id) values (?1, ?2) on conflict do nothing", nativeQuery = true)
    void ensureExists(UUID studentId, UUID skillId);

    /** Khóa dòng để hai câu trả lời đồng thời của cùng học sinh/kỹ năng không ghi đè nhau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SkillProgress p where p.studentId = ?1 and p.skillId = ?2")
    Optional<SkillProgress> findForUpdate(UUID studentId, UUID skillId);

    List<SkillProgress> findByStudentId(UUID studentId);

    List<SkillProgress> findByStudentIdIn(java.util.Collection<UUID> studentIds);
}
