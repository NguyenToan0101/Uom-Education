package vn.uom.content.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Cây nội dung MẪU (Toán 2 – Kết nối tri thức, tập 1, rút gọn) để chạy thử.
 * Tên bài chỉ mang tính minh họa – dữ liệu thật phải nhập từ SGK và CT GDPT 2018 qua công cụ nhập liệu.
 */
@Component
@Order(5)
@ConditionalOnProperty(name = "uom.dev-seed", havingValue = "true")
class DevContentSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevContentSeeder.class);

    private final TextbookRepository textbooks;
    private final TopicRepository topics;
    private final LessonRepository lessons;
    private final SkillRepository skills;
    private final ContentImportService importer;

    DevContentSeeder(TextbookRepository textbooks, TopicRepository topics, LessonRepository lessons, SkillRepository skills,
                     ContentImportService importer) {
        this.importer = importer;
        this.textbooks = textbooks;
        this.topics = topics;
        this.lessons = lessons;
        this.skills = skills;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (skills.findByCode("TOAN.2.PT.01").isPresent()) return;

        Map<String, Skill> sk = Map.of(
                "TOAN.2.SO.01", new Skill("TOAN.2.SO.01", "TOAN", 2, "Số và phép tính",
                        "Đếm, đọc, viết, so sánh các số trong phạm vi 100; nhận biết số chục, số đơn vị."),
                "TOAN.2.PT.01", new Skill("TOAN.2.PT.01", "TOAN", 2, "Số và phép tính",
                        "Thực hiện được phép cộng, phép trừ (qua 10) trong phạm vi 20."),
                "TOAN.2.PT.02", new Skill("TOAN.2.PT.02", "TOAN", 2, "Số và phép tính",
                        "Thực hiện được phép cộng, phép trừ (có nhớ) trong phạm vi 100."),
                "TOAN.2.PT.03", new Skill("TOAN.2.PT.03", "TOAN", 2, "Số và phép tính",
                        "Giải được bài toán thực tế một bước liên quan đến phép cộng, phép trừ (thêm, bớt, nhiều hơn, ít hơn)."),
                "TOAN.2.DL.01", new Skill("TOAN.2.DL.01", "TOAN", 2, "Hình học và Đo lường",
                        "Nhận biết và sử dụng được đơn vị đo khối lượng ki-lô-gam (kg), dung tích lít (l)."));
        skills.saveAll(sk.values());

        Textbook book = textbooks.save(new Textbook("TOAN", "KNTT", 2, 1, "Toán 2 – Tập một (mẫu)"));
        record L(String title, int week, List<String> skillCodes) {}
        record T(String title, List<L> lessons) {}
        List<T> tree = List.of(
                new T("Ôn tập và bổ sung", List.of(
                        new L("Ôn tập các số đến 100", 1, List.of("TOAN.2.SO.01")),
                        new L("Tia số. Số liền trước, số liền sau", 2, List.of("TOAN.2.SO.01")))),
                new T("Phép cộng, phép trừ trong phạm vi 20", List.of(
                        new L("Phép cộng (qua 10) trong phạm vi 20", 4, List.of("TOAN.2.PT.01")),
                        new L("Phép trừ (qua 10) trong phạm vi 20", 5, List.of("TOAN.2.PT.01")),
                        new L("Bài toán về thêm, bớt một số đơn vị", 6, List.of("TOAN.2.PT.03")))),
                new T("Làm quen với khối lượng, dung tích", List.of(
                        new L("Ki-lô-gam", 8, List.of("TOAN.2.DL.01")),
                        new L("Lít", 9, List.of("TOAN.2.DL.01")))),
                new T("Phép cộng, phép trừ (có nhớ) trong phạm vi 100", List.of(
                        new L("Phép cộng (có nhớ) số có hai chữ số với số có hai chữ số", 11, List.of("TOAN.2.PT.02")),
                        new L("Phép trừ (có nhớ) số có hai chữ số cho số có hai chữ số", 13, List.of("TOAN.2.PT.02", "TOAN.2.PT.03")))));

        int ti = 0;
        for (T t : tree) {
            Topic topic = topics.save(new Topic(book.getId(), t.title(), ++ti));
            int li = 0;
            for (L l : t.lessons()) {
                Lesson lesson = lessons.save(new Lesson(topic.getId(), l.title(), ++li, l.week()));
                lessons.flush();
                for (String code : l.skillCodes()) skills.link(lesson.getId(), sk.get(code).getId());
            }
        }
        log.info("[dev-seed] Đã tạo cây nội dung mẫu Toán 2 (KNTT) với {} kỹ năng", sk.size());
        seedVietnamese2();
    }

    /** Tiếng Việt 2 (mẫu, rút gọn) – dùng cho phân hệ Luyện đọc. Nhập qua cùng đường với công cụ nhập liệu. */
    private void seedVietnamese2() {
        importer.importTextbook(new ContentImportService.ImportTextbook("TIENG_VIET", "KNTT", 2, 1, "Tiếng Việt 2 – Tập một (mẫu)",
                List.of(new ContentImportService.ImportSkill("TV.2.DOC.01", "Đọc",
                                "Đọc đúng các tiếng, từ, câu trong văn bản; đọc rõ ràng, tốc độ khoảng 40–60 tiếng/phút."),
                        new ContentImportService.ImportSkill("TV.2.DOC.02", "Đọc",
                                "Hiểu nội dung chính của đoạn văn, câu chuyện ngắn; trả lời được câu hỏi về chi tiết nổi bật."),
                        new ContentImportService.ImportSkill("TV.2.VIET.01", "Viết",
                                "Viết được 2–3 câu kể, tả ngắn về người, vật, sự việc gần gũi.")),
                List.of(new ContentImportService.ImportTopic("Em lớn lên từng ngày", List.of(
                                new ContentImportService.ImportLesson("Bé Mai đã lớn", 1, List.of("TV.2.DOC.01", "TV.2.DOC.02")),
                                new ContentImportService.ImportLesson("Thời gian biểu", 2, List.of("TV.2.DOC.01")))),
                        new ContentImportService.ImportTopic("Đi học vui sao", List.of(
                                new ContentImportService.ImportLesson("Ngày hôm qua đâu rồi?", 3, List.of("TV.2.DOC.01", "TV.2.DOC.02")),
                                new ContentImportService.ImportLesson("Viết đoạn văn kể về một việc em đã làm", 4,
                                        List.of("TV.2.VIET.01")))))));
    }
}
