package vn.uom.notification.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class EmailSender {
    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);
    private final JavaMailSender mail;
    private final String from;

    EmailSender(JavaMailSender mail, @Value("${uom.mail.from}") String from) {
        this.mail = mail;
        this.from = from;
    }

    /** Lỗi gửi → ném ra để Modulith giữ sự kiện ở trạng thái chưa hoàn tất và gửi lại sau. */
    @ApplicationModuleListener
    void on(EmailRequested e) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(from);
        msg.setTo(e.to());
        msg.setSubject(e.subject());
        msg.setText(e.body());
        mail.send(msg);
        log.debug("Đã gửi email '{}'", e.subject());
    }
}
