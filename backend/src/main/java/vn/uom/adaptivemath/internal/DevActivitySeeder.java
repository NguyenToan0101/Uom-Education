package vn.uom.adaptivemath.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import vn.uom.content.ContentCatalog;
import vn.uom.content.SkillRef;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.LearningEventService;
import vn.uom.learning.LearningModule;
import vn.uom.learning.LearningQueries;
import vn.uom.learning.RecordLearningEvent;
import vn.uom.questionbank.QuestionBank;
import vn.uom.questionbank.QuestionView;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Lịch sử luyện Toán 2 tuần qua cho học sinh mẫu – để dashboard giáo viên/phụ huynh có số liệu khi chạy thử.
 * Ghi qua LearningEventService như mọi phân hệ khác (tiến độ kỹ năng, sao, huy hiệu tự cập nhật).
 */
@Component
@Order(50)
@ConditionalOnProperty(name = "uom.dev-seed", havingValue = "true")
class DevActivitySeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevActivitySeeder.class);

    private final StudentDirectory students;
    private final LearningQueries queries;
    private final LearningEventService learning;
    private final ContentCatalog content;
    private final QuestionBank bank;
    private final Clock clock;

    DevActivitySeeder(StudentDirectory students, LearningQueries queries, LearningEventService learning,
                      ContentCatalog content, QuestionBank bank, Clock clock) {
        this.students = students;
        this.queries = queries;
        this.learning = learning;
        this.content = content;
        this.bank = bank;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!queries.activeStudentsSince(Instant.EPOCH).isEmpty()) return;
        List<SkillRef> skills = content.skillsOf("TOAN", 2);
        if (skills.isEmpty()) return;
        Random r = new Random(7);
        // Tên → (xác suất đúng, số ngày học trong 14 ngày). "Hải" không học gần đây → cờ "không hoạt động".
        Map<String, double[]> profiles = Map.of("An", new double[]{0.8, 5}, "Bình", new double[]{0.9, 10},
                "Chi", new double[]{0.75, 8}, "Dũng", new double[]{0.35, 6}, "Giang", new double[]{0.85, 3});
        int total = 0;
        Instant now = clock.instant();
        for (UUID studentId : candidates()) {
            StudentRef s = students.find(studentId).orElse(null);
            if (s == null || !profiles.containsKey(s.givenName())) continue;
            double p = profiles.get(s.givenName())[0];
            int days = (int) profiles.get(s.givenName())[1];
            List<Integer> dayOffsets = new ArrayList<>();
            for (int d = 1; d <= 14; d++) dayOffsets.add(d);
            Collections.shuffle(dayOffsets, r);
            for (int d : dayOffsets.subList(0, days)) {
                SkillRef skill = skills.get(r.nextInt(skills.size()));
                List<QuestionView> pool = bank.approvedBySkill(skill.id(), s.schoolId(), 50);
                if (pool.isEmpty()) continue;
                String session = "seed-" + s.id().toString().substring(0, 8) + "-" + d;
                Instant at = now.minus(Duration.ofDays(d)).minus(Duration.ofHours(r.nextInt(5)));
                for (int i = 0; i < 8; i++) {
                    QuestionView q = pool.get(r.nextInt(pool.size()));
                    boolean ok = r.nextDouble() < p;
                    learning.record(RecordLearningEvent.answer(s.id(), LearningModule.ADAPTIVE_MATH, session, q.id(),
                            List.of(skill.id()), ok, ok ? BigDecimal.ONE : BigDecimal.ZERO, BigDecimal.ONE,
                            15000 + r.nextInt(40000), 1, at.plusSeconds(40L * i), session + ":" + i));
                    total++;
                }
            }
        }
        log.info("[dev-seed] Đã tạo {} kết quả luyện tập mẫu", total);
    }

    private List<UUID> candidates() {
        return students.findClassByCode("UM2A26").map(c -> students.studentsOfClass(c.id()).stream().map(StudentRef::id).toList())
                .orElse(List.of());
    }
}
