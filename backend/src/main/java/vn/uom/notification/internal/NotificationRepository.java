package vn.uom.notification.internal;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findByRecipientKindAndRecipientIdOrderByCreatedAtDesc(String kind, UUID recipientId, Pageable page);

    long countByRecipientKindAndRecipientIdAndReadAtIsNull(String kind, UUID recipientId);
}
