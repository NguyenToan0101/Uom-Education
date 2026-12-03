package vn.uom.content.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SubjectRepository extends JpaRepository<Subject, String> {
    List<Subject> findAllByOrderBySortOrder();
}

interface BookSeriesRepository extends JpaRepository<BookSeries, String> {
}

interface TextbookRepository extends JpaRepository<Textbook, UUID> {
    @Query("""
            select t from Textbook t
            where (:subject is null or t.subjectCode = :subject)
              and (:series is null or t.bookSeriesCode = :series)
              and (:grade is null or t.gradeLevel = :grade)
            order by t.subjectCode, t.gradeLevel, t.bookSeriesCode, t.volume""")
    List<Textbook> search(String subject, String series, Integer grade);

    Optional<Textbook> findBySubjectCodeAndBookSeriesCodeAndGradeLevelAndVolume(String subject, String series, int grade, int volume);
}

interface TopicRepository extends JpaRepository<Topic, UUID> {
    List<Topic> findByTextbookIdOrderBySortOrder(UUID textbookId);

    Optional<Topic> findFirstByTextbookIdAndTitle(UUID textbookId, String title);
}

interface LessonRepository extends JpaRepository<Lesson, UUID> {
    List<Lesson> findByTopicIdInOrderBySortOrder(Collection<UUID> topicIds);

    Optional<Lesson> findFirstByTopicIdAndTitle(UUID topicId, String title);
}

interface SkillRepository extends JpaRepository<Skill, UUID> {
    Optional<Skill> findByCode(String code);

    List<Skill> findBySubjectCodeAndGradeLevelOrderByCode(String subjectCode, int gradeLevel);

    @Query(value = "select s.* from skill s join lesson_skill ls on ls.skill_id = s.id where ls.lesson_id = ?1 order by s.code",
            nativeQuery = true)
    List<Skill> findByLesson(UUID lessonId);

    @Query(value = "select ls.lesson_id from lesson_skill ls where ls.skill_id = ?1", nativeQuery = true)
    List<UUID> lessonIdsWithSkill(UUID skillId);

    @Query(value = "select cast(ls.lesson_id as varchar) || ':' || cast(ls.skill_id as varchar) from lesson_skill ls where ls.lesson_id in (?1)",
            nativeQuery = true)
    List<String> lessonSkillPairs(Collection<UUID> lessonIds);

    @Modifying
    @Query(value = "insert into lesson_skill (lesson_id, skill_id) values (?1, ?2) on conflict do nothing", nativeQuery = true)
    void link(UUID lessonId, UUID skillId);
}
