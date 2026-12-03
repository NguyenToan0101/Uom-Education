package vn.uom.notification.internal;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uom.identity.AdultContact;
import vn.uom.identity.StudentDirectory;
import vn.uom.notification.NotificationMessage;
import vn.uom.notification.Notifier;

import java.time.Clock;
import java.util.UUID;

@Service
@Transactional
class NotifierImpl implements Notifier {
    static final String STUDENT = "STUDENT";
    static final String USER = "USER";

    private final NotificationRepository repo;
    private final StudentDirectory students;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    NotifierImpl(NotificationRepository repo, StudentDirectory students, ApplicationEventPublisher publisher, Clock clock) {
        this.repo = repo;
        this.students = students;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    public void notifyStudent(UUID studentId, NotificationMessage m) {
        repo.save(new Notification(STUDENT, studentId, m.type(), m.title(), m.body(), m.link(), clock.instant()));
    }

    @Override
    public void notifyAdult(AdultContact recipient, NotificationMessage m, boolean alsoEmail) {
        repo.save(new Notification(USER, recipient.userId(), m.type(), m.title(), m.body(), m.link(), clock.instant()));
        if (alsoEmail && recipient.email() != null) {
            publisher.publishEvent(new EmailRequested(recipient.email(), m.title(),
                    "Xin chào " + recipient.displayName() + ",\n\n" + m.body() + "\n\n— Ươm"));
        }
    }

    @Override
    public void notifyParentsOf(UUID studentId, NotificationMessage m, boolean alsoEmail) {
        students.consentingParentsOf(studentId).forEach(p -> notifyAdult(p, m, alsoEmail));
    }
}
