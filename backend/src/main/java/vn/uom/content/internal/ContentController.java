package vn.uom.content.internal;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.uom.content.SkillRef;
import vn.uom.shared.api.ApiException;

import java.util.*;

/** Đọc cây nội dung: Môn → Bộ sách → Lớp → Chủ đề → Bài học → Kỹ năng. */
@RestController
@RequestMapping("/api/content")
@Transactional(readOnly = true)
class ContentController {
    private final SubjectRepository subjects;
    private final BookSeriesRepository series;
    private final TextbookRepository textbooks;
    private final TopicRepository topics;
    private final LessonRepository lessons;
    private final SkillRepository skills;

    ContentController(SubjectRepository subjects, BookSeriesRepository series, TextbookRepository textbooks,
                      TopicRepository topics, LessonRepository lessons, SkillRepository skills) {
        this.subjects = subjects;
        this.series = series;
        this.textbooks = textbooks;
        this.topics = topics;
        this.lessons = lessons;
        this.skills = skills;
    }

    record CodeName(String code, String name) {}

    record TextbookView(UUID id, String subjectCode, String bookSeriesCode, int gradeLevel, int volume, String title) {}

    record LessonNode(UUID id, String title, Integer weekNo, List<UUID> skillIds) {}

    record TopicNode(UUID id, String title, List<LessonNode> lessons) {}

    record TextbookTree(TextbookView textbook, List<TopicNode> topics, List<SkillRef> skills) {}

    @GetMapping("/subjects")
    List<CodeName> subjects() {
        return subjects.findAllByOrderBySortOrder().stream().map(s -> new CodeName(s.code, s.name)).toList();
    }

    @GetMapping("/book-series")
    List<CodeName> bookSeries() {
        return series.findAll().stream().map(s -> new CodeName(s.code, s.name)).toList();
    }

    @GetMapping("/textbooks")
    List<TextbookView> textbooks(@RequestParam(required = false) String subject,
                                 @RequestParam(required = false) String series,
                                 @RequestParam(required = false) Integer grade) {
        return textbooks.search(subject, series, grade).stream().map(ContentController::view).toList();
    }

    /** Toàn bộ cây của một cuốn sách – dùng cho bộ chọn phạm vi bài học khi giao bài / tạo đề. */
    @GetMapping("/textbooks/{id}/tree")
    TextbookTree tree(@PathVariable UUID id) {
        Textbook book = textbooks.findById(id).orElseThrow(() -> ApiException.notFound("sách"));
        List<Topic> ts = topics.findByTextbookIdOrderBySortOrder(id);
        List<Lesson> ls = ts.isEmpty() ? List.of()
                : lessons.findByTopicIdInOrderBySortOrder(ts.stream().map(Topic::getId).toList());

        Map<UUID, List<UUID>> skillsByLesson = new HashMap<>();
        if (!ls.isEmpty()) {
            for (String pair : skills.lessonSkillPairs(ls.stream().map(Lesson::getId).toList())) {
                String[] p = pair.split(":");
                skillsByLesson.computeIfAbsent(UUID.fromString(p[0]), k -> new ArrayList<>()).add(UUID.fromString(p[1]));
            }
        }
        Map<UUID, List<LessonNode>> byTopic = new LinkedHashMap<>();
        for (Lesson l : ls) {
            byTopic.computeIfAbsent(l.topicId, k -> new ArrayList<>())
                    .add(new LessonNode(l.getId(), l.title, l.weekNo, skillsByLesson.getOrDefault(l.getId(), List.of())));
        }
        List<TopicNode> nodes = ts.stream()
                .map(t -> new TopicNode(t.getId(), t.title, byTopic.getOrDefault(t.getId(), List.of()))).toList();
        Set<UUID> usedSkills = new HashSet<>();
        skillsByLesson.values().forEach(usedSkills::addAll);
        List<SkillRef> skillRefs = skills.findAllById(usedSkills).stream().map(ContentCatalogImpl::toRef)
                .sorted(Comparator.comparing(SkillRef::code)).toList();
        return new TextbookTree(view(book), nodes, skillRefs);
    }

    @GetMapping("/skills")
    List<SkillRef> skills(@RequestParam String subject, @RequestParam int grade) {
        return skills.findBySubjectCodeAndGradeLevelOrderByCode(subject, grade).stream()
                .map(ContentCatalogImpl::toRef).toList();
    }

    private static TextbookView view(Textbook t) {
        return new TextbookView(t.getId(), t.subjectCode, t.bookSeriesCode, t.gradeLevel, t.volume, t.title);
    }
}
