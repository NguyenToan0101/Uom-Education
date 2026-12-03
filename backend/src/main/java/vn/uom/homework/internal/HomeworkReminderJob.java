package vn.uom.homework.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.notification.NotificationMessage;
import vn.uom.notification.Notifier;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 17:00 hằng ngày (giờ VN): nhắc học sinh chưa nộp những bài hết hạn trong 24 giờ tới (và phụ huynh, trong ứng dụng).
 * Mỗi bài chỉ nhắc một lần (reminder_sent_at). Chạy nhiều instance: cần khóa phân tán (ShedLock) – xem README.
 */
@Component
class HomeworkReminderJob {
    private static final Logger log = LoggerFactory.getLogger(HomeworkReminderJob.class);

    private final HomeworkRepository homeworks;
    private final HomeworkAttemptRepository attempts;
    private final StudentDirectory students;
    private final Notifier notifier;
    private final Clock clock;

    HomeworkReminderJob(HomeworkRepository homeworks, HomeworkAttemptRepository attempts, StudentDirectory students,
                        Notifier notifier, Clock clock) {
        this.homeworks = homeworks;
        this.attempts = attempts;
        this.students = students;
        this.notifier = notifier;
        this.clock = clock;
    }

    @Scheduled(cron = "${uom.homework.reminder-cron:0 0 17 * * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public void remindDueSoon() {
        Instant now = clock.instant();
        int sent = 0;
        for (Homework h : homeworks.dueSoonWithoutReminder(now, now.plus(Duration.ofHours(24)))) {
            Set<UUID> submitted = attempts.findByHomeworkIdOrderByStudentIdAscAttemptNoAsc(h.getId()).stream()
                    .filter(HomeworkAttempt::submitted).map(a -> a.studentId).collect(Collectors.toSet());
            for (StudentRef s : students.studentsOfClass(h.classId)) {
                if (submitted.contains(s.id())) continue;
                String body = h.title + " – hạn nộp " + VnTime.format(h.dueAt);
                notifier.notifyStudent(s.id(), new NotificationMessage("HOMEWORK_DUE_SOON", "Sắp hết hạn nộp bài!", body,
                        "/hoc-sinh/bai-tap/" + h.getId()));
                notifier.notifyParentsOf(s.id(), new NotificationMessage("HOMEWORK_DUE_SOON",
                        s.givenName() + " chưa nộp bài tập", body, "/phu-huynh/hoc-sinh/" + s.id()), false);
                sent++;
            }
            h.reminderSentAt = now;
        }
        if (sent > 0) log.info("Đã nhắc {} học sinh về bài tập sắp hết hạn", sent);
    }
}
