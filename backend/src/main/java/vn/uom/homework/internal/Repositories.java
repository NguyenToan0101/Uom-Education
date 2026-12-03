package vn.uom.homework.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface HomeworkRepository extends JpaRepository<Homework, UUID> {
    List<Homework> findByClassIdOrderByCreatedAtDesc(UUID classId);

    @Query("select h from Homework h where h.classId = ?1 and h.status <> vn.uom.homework.internal.Homework.Status.DRAFT order by coalesce(h.dueAt, h.assignedAt) desc")
    List<Homework> visibleToClass(UUID classId);

    @Query("select h from Homework h where h.status = vn.uom.homework.internal.Homework.Status.ASSIGNED and h.reminderSentAt is null and h.dueAt > ?1 and h.dueAt <= ?2")
    List<Homework> dueSoonWithoutReminder(Instant from, Instant to);
}

interface HomeworkItemRepository extends JpaRepository<HomeworkItem, HomeworkItem.Key> {
    List<HomeworkItem> findByHomeworkIdOrderByPosition(UUID homeworkId);

    void deleteByHomeworkId(UUID homeworkId);

    @Query("select i.homeworkId, count(i) from HomeworkItem i where i.homeworkId in ?1 group by i.homeworkId")
    List<Object[]> countByHomework(Collection<UUID> homeworkIds);
}

interface HomeworkAttemptRepository extends JpaRepository<HomeworkAttempt, UUID> {
    List<HomeworkAttempt> findByHomeworkIdAndStudentIdOrderByAttemptNo(UUID homeworkId, UUID studentId);

    List<HomeworkAttempt> findByHomeworkIdOrderByStudentIdAscAttemptNoAsc(UUID homeworkId);

    List<HomeworkAttempt> findByStudentIdAndHomeworkIdIn(UUID studentId, Collection<UUID> homeworkIds);

    List<HomeworkAttempt> findByHomeworkIdIn(Collection<UUID> homeworkIds);

    Optional<HomeworkAttempt> findFirstByHomeworkIdAndStudentIdAndStatus(UUID homeworkId, UUID studentId,
                                                                         HomeworkAttempt.Status status);

    long countByHomeworkId(UUID homeworkId);
}
