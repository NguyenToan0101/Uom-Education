package vn.uom.notification;

import vn.uom.identity.AdultContact;

import java.util.UUID;

/** API gửi thông báo trong ứng dụng (+ email cho người lớn). Học sinh không nhận email. */
public interface Notifier {

    void notifyStudent(UUID studentId, NotificationMessage message);

    void notifyAdult(AdultContact recipient, NotificationMessage message, boolean alsoEmail);

    /** Gửi cho các phụ huynh đã đồng ý của học sinh. */
    void notifyParentsOf(UUID studentId, NotificationMessage message, boolean alsoEmail);
}
