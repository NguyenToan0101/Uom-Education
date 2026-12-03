package vn.uom.notification.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import vn.uom.shared.persistence.AssignedIdEntity;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification")
class Notification extends AssignedIdEntity {
    private String recipientKind;
    private UUID recipientId;
    private String type;
    private String title;
    private String body;
    private String link;
    private Instant readAt;
    private Instant createdAt;

    protected Notification() {}

    Notification(String recipientKind, UUID recipientId, String type, String title, String body, String link, Instant at) {
        this.recipientKind = recipientKind;
        this.recipientId = recipientId;
        this.type = type;
        this.title = title;
        this.body = body;
        this.link = link;
        this.createdAt = at;
    }

    String getRecipientKind() { return recipientKind; }
    UUID getRecipientId() { return recipientId; }
    String getType() { return type; }
    String getTitle() { return title; }
    String getBody() { return body; }
    String getLink() { return link; }
    Instant getReadAt() { return readAt; }
    Instant getCreatedAt() { return createdAt; }

    void markRead(Instant at) {
        if (readAt == null) readAt = at;
    }
}
