package vn.uom.questionbank.internal;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.content.ContentCatalog;
import vn.uom.content.LessonRef;
import vn.uom.content.SkillRef;
import vn.uom.questionbank.CognitiveLevel;
import vn.uom.questionbank.QuestionBody;
import vn.uom.questionbank.QuestionBody.Choice;
import vn.uom.questionbank.QuestionBody.Statement;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Vài câu hỏi mẫu (kho chung, đã duyệt) cho Toán 2 – chạy sau DevContentSeeder. */
@Component
@Order(20)
@ConditionalOnProperty(name = "uom.dev-seed", havingValue = "true")
class DevQuestionSeeder implements ApplicationRunner {
    private final QuestionRepository repo;
    private final ContentCatalog content;
    private final Clock clock;

    DevQuestionSeeder(QuestionRepository repo, ContentCatalog content, Clock clock) {
        this.repo = repo;
        this.content = content;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repo.count() > 0) return;
        SkillRef add20 = content.skillByCode("TOAN.2.PT.01").orElse(null);
        SkillRef word = content.skillByCode("TOAN.2.PT.03").orElse(null);
        if (add20 == null || word == null) return;
        UUID lessonAdd = content.lessonsWithSkill(add20.id()).stream().findFirst().map(LessonRef::id).orElse(null);
        UUID lessonWord = content.lessonsWithSkill(word.id()).stream().findFirst().map(LessonRef::id).orElse(null);

        save(new QuestionBody.SingleChoice("8 + 5 = ?", List.of(),
                List.of(new Choice("a", "12", null), new Choice("b", "13", null), new Choice("c", "14", null)), "b"),
                CognitiveLevel.M1, lessonAdd, add20.id(), "8 + 2 = 10, 10 + 3 = 13");
        save(new QuestionBody.FillBlank("9 + {{b1}} = 15", List.of(), Map.of("b1", List.of("6")), null),
                CognitiveLevel.M2, lessonAdd, add20.id(), "15 − 9 = 6");
        save(new QuestionBody.TrueFalse("Đúng ghi Đ, sai ghi S:", List.of(), List.of(
                new Statement("s1", "7 + 6 = 13", true),
                new Statement("s2", "14 − 8 = 7", false))),
                CognitiveLevel.M1, lessonAdd, add20.id(), "14 − 8 = 6");
        save(new QuestionBody.SingleChoice(
                "Lan có 9 cái kẹo, mẹ cho Lan thêm 4 cái kẹo nữa. Hỏi Lan có tất cả bao nhiêu cái kẹo?", List.of(),
                List.of(new Choice("a", "5 cái kẹo", null), new Choice("b", "13 cái kẹo", null), new Choice("c", "12 cái kẹo", null)), "b"),
                CognitiveLevel.M2, lessonWord, word.id(), "9 + 4 = 13 (cái kẹo)");
        save(new QuestionBody.Ordering("Sắp xếp các số theo thứ tự từ bé đến lớn:", List.of(),
                List.of(new Choice("x", "17", null), new Choice("y", "9", null), new Choice("z", "12", null)), List.of("y", "z", "x")),
                CognitiveLevel.M1, lessonAdd, add20.id(), null);

        // Kho luyện tập sinh tự động cho Toán thích ứng (mẫu).
        DevMathGenerator gen = new DevMathGenerator(2026);
        generated("TOAN.2.SO.01", gen.numbersTo100(16));
        generated("TOAN.2.PT.01", gen.addSubWithin20(25));
        generated("TOAN.2.PT.02", gen.addSubWithin100(20));
        generated("TOAN.2.PT.03", gen.wordProblems(15));
        generated("TOAN.2.DL.01", gen.measures(12));
        save(new QuestionBody.ShortAnswer("Em hãy viết một bài toán có lời văn dùng phép cộng 8 + 5 và giải bài toán đó.",
                List.of(), "Bình có 8 viên bi, An cho Bình thêm 5 viên bi. Bình có tất cả 13 viên bi.",
                List.of(new QuestionBody.RubricItem("Đặt được bài toán đúng phép tính", 1, "Có dữ kiện 8 và 5, câu hỏi hợp lý"),
                        new QuestionBody.RubricItem("Giải đúng và có đáp số", 1, "8 + 5 = 13"))),
                CognitiveLevel.M3, lessonWord, word.id(), null);
    }

    private void generated(String skillCode, List<DevMathGenerator.Gen> items) {
        SkillRef skill = content.skillByCode(skillCode).orElse(null);
        if (skill == null) return;
        UUID lesson = content.lessonsWithSkill(skill.id()).stream().findFirst().map(LessonRef::id).orElse(null);
        for (DevMathGenerator.Gen g : items) {
            if (!g.body().validate().isEmpty()) continue;
            save(g.body(), g.level(), lesson, skill.id(), g.explanation());
        }
    }

    private void save(QuestionBody body, CognitiveLevel level, UUID lessonId, UUID skillId, String explanation) {
        Question q = new Question(null, body, level, lessonId, Set.of(skillId), explanation, Question.Source.MANUAL, null, clock.instant());
        q.approve(clock.instant());
        repo.save(q);
    }
}
