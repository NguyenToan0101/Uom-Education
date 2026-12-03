package vn.uom.content.internal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.content.ContentCatalog;
import vn.uom.content.LessonRef;
import vn.uom.content.SkillRef;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
class ContentCatalogImpl implements ContentCatalog {
    private final SkillRepository skills;
    private final LessonRepository lessons;
    private final TopicRepository topics;
    private final TextbookRepository textbooks;
    private final SubjectRepository subjects;

    ContentCatalogImpl(SkillRepository skills, LessonRepository lessons, TopicRepository topics, TextbookRepository textbooks,
                       SubjectRepository subjects) {
        this.subjects = subjects;
        this.skills = skills;
        this.lessons = lessons;
        this.topics = topics;
        this.textbooks = textbooks;
    }

    @Override
    public Set<UUID> missingSkills(Collection<UUID> skillIds) {
        Set<UUID> missing = new HashSet<>(skillIds);
        skills.findAllById(skillIds).forEach(s -> missing.remove(s.getId()));
        return missing;
    }

    @Override
    public Optional<SkillRef> skillByCode(String code) {
        return skills.findByCode(code).map(ContentCatalogImpl::toRef);
    }

    @Override
    public List<SkillRef> skills(Collection<UUID> skillIds) {
        return skills.findAllById(skillIds).stream().map(ContentCatalogImpl::toRef).toList();
    }

    @Override
    public Optional<LessonRef> lesson(UUID lessonId) {
        return lessons.findById(lessonId).map(this::toRef);
    }

    @Override
    public List<SkillRef> skillsOfLesson(UUID lessonId) {
        return skills.findByLesson(lessonId).stream().map(ContentCatalogImpl::toRef).toList();
    }

    @Override
    public List<LessonRef> lessonsWithSkill(UUID skillId) {
        return lessons.findAllById(skills.lessonIdsWithSkill(skillId)).stream().map(this::toRef).toList();
    }

    @Override
    public List<SkillRef> skillsOf(String subjectCode, int gradeLevel) {
        return skills.findBySubjectCodeAndGradeLevelOrderByCode(subjectCode, gradeLevel).stream()
                .map(ContentCatalogImpl::toRef).toList();
    }

    @Override
    public Optional<String> subjectName(String subjectCode) {
        return subjects.findById(subjectCode).map(s -> s.name);
    }

    static SkillRef toRef(Skill s) {
        return new SkillRef(s.getId(), s.code, s.subjectCode, s.gradeLevel, s.strand, s.description);
    }

    private LessonRef toRef(Lesson l) {
        Topic t = topics.findById(l.topicId).orElseThrow();
        Textbook b = textbooks.findById(t.textbookId).orElseThrow();
        return new LessonRef(l.getId(), l.title, t.getId(), t.title, b.getId(), b.subjectCode, b.bookSeriesCode, b.gradeLevel);
    }
}
