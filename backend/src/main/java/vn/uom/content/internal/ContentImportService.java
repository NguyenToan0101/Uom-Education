package vn.uom.content.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.shared.api.ApiException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Nhập cây nội dung một cuốn sách (kèm kỹ năng) từ JSON. Chạy lại được nhiều lần (upsert):
 * sách theo (môn, bộ sách, lớp, tập), kỹ năng theo mã, chủ đề theo tên trong sách, bài theo tên trong chủ đề.
 */
@Service
class ContentImportService {

    record ImportSkill(@NotBlank @Size(max = 40) @Pattern(regexp = "[A-Z0-9_.]+") String code,
                       @Size(max = 120) String strand, @NotBlank String description) {}

    record ImportLesson(@NotBlank @Size(max = 300) String title, Integer weekNo, List<String> skillCodes) {}

    record ImportTopic(@NotBlank @Size(max = 300) String title, @Valid List<ImportLesson> lessons) {}

    record ImportTextbook(@NotBlank String subjectCode, @NotBlank String bookSeriesCode, @Min(1) @Max(5) int gradeLevel,
                         @Min(1) @Max(4) int volume, @NotBlank @Size(max = 200) String title,
                         @Valid List<ImportSkill> skills, @Valid List<ImportTopic> topics) {}

    record ImportReport(UUID textbookId, int skillsCreated, int skillsUpdated, int topicsCreated, int lessonsCreated,
                        int links, List<String> warnings) {}

    private final SubjectRepository subjects;
    private final BookSeriesRepository series;
    private final TextbookRepository textbooks;
    private final TopicRepository topics;
    private final LessonRepository lessons;
    private final SkillRepository skills;

    ContentImportService(SubjectRepository subjects, BookSeriesRepository series, TextbookRepository textbooks,
                         TopicRepository topics, LessonRepository lessons, SkillRepository skills) {
        this.subjects = subjects;
        this.series = series;
        this.textbooks = textbooks;
        this.topics = topics;
        this.lessons = lessons;
        this.skills = skills;
    }

    @Transactional
    ImportReport importTextbook(ImportTextbook in) {
        if (!subjects.existsById(in.subjectCode())) throw ApiException.badRequest("UNKNOWN_SUBJECT", "Môn không tồn tại: " + in.subjectCode());
        if (!series.existsById(in.bookSeriesCode())) throw ApiException.badRequest("UNKNOWN_SERIES", "Bộ sách không tồn tại: " + in.bookSeriesCode());
        List<String> warnings = new ArrayList<>();
        int sCreated = 0, sUpdated = 0, tCreated = 0, lCreated = 0, links = 0;

        Map<String, Skill> byCode = new HashMap<>();
        for (ImportSkill s : in.skills() == null ? List.<ImportSkill>of() : in.skills()) {
            Skill existing = skills.findByCode(s.code()).orElse(null);
            if (existing == null) {
                existing = skills.save(new Skill(s.code(), in.subjectCode(), in.gradeLevel(), s.strand(), s.description()));
                sCreated++;
            } else {
                if (!existing.subjectCode.equals(in.subjectCode()) || existing.gradeLevel != in.gradeLevel()) {
                    warnings.add("Kỹ năng " + s.code() + " đã có ở môn/lớp khác – giữ nguyên môn/lớp cũ");
                }
                existing.strand = s.strand();
                existing.description = s.description();
                sUpdated++;
            }
            byCode.put(s.code(), existing);
        }

        Textbook book = textbooks.findBySubjectCodeAndBookSeriesCodeAndGradeLevelAndVolume(
                in.subjectCode(), in.bookSeriesCode(), in.gradeLevel(), in.volume()).orElse(null);
        if (book == null) {
            book = textbooks.save(new Textbook(in.subjectCode(), in.bookSeriesCode(), in.gradeLevel(), in.volume(), in.title()));
        } else {
            book.title = in.title();
        }

        int ti = 0;
        for (ImportTopic t : in.topics() == null ? List.<ImportTopic>of() : in.topics()) {
            ti++;
            Topic topic = topics.findFirstByTextbookIdAndTitle(book.getId(), t.title()).orElse(null);
            if (topic == null) {
                topic = topics.save(new Topic(book.getId(), t.title(), ti));
                tCreated++;
            } else {
                topic.sortOrder = ti;
            }
            int li = 0;
            for (ImportLesson l : t.lessons() == null ? List.<ImportLesson>of() : t.lessons()) {
                li++;
                Lesson lesson = lessons.findFirstByTopicIdAndTitle(topic.getId(), l.title()).orElse(null);
                if (lesson == null) {
                    lesson = lessons.save(new Lesson(topic.getId(), l.title(), li, l.weekNo()));
                    lCreated++;
                } else {
                    lesson.sortOrder = li;
                    lesson.weekNo = l.weekNo();
                }
                lessons.flush();
                for (String code : l.skillCodes() == null ? List.<String>of() : l.skillCodes()) {
                    Skill sk = byCode.containsKey(code) ? byCode.get(code) : skills.findByCode(code).orElse(null);
                    if (sk == null) {
                        warnings.add("Bài \"" + l.title() + "\": không có kỹ năng " + code);
                        continue;
                    }
                    skills.link(lesson.getId(), sk.getId());
                    links++;
                }
            }
        }
        return new ImportReport(book.getId(), sCreated, sUpdated, tCreated, lCreated, links, warnings);
    }
}
