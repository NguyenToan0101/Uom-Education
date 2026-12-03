package vn.uom.notification.internal;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.uom.shared.api.ApiException;
import vn.uom.shared.security.AuthPrincipal;
import vn.uom.shared.security.CurrentUser;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
class NotificationController {
    private final NotificationRepository repo;
    private final Clock clock;

    NotificationController(NotificationRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    record NotificationView(UUID id, String type, String title, String body, String link, boolean read, Instant createdAt) {}

    record UnreadCount(long unread) {}

    @GetMapping
    @Transactional(readOnly = true)
    List<NotificationView> mine(@RequestParam(defaultValue = "0") int page) {
        AuthPrincipal p = CurrentUser.get();
        return repo.findByRecipientKindAndRecipientIdOrderByCreatedAtDesc(kind(p), p.id(), PageRequest.of(page, 30)).stream()
                .map(n -> new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
                        n.getReadAt() != null, n.getCreatedAt()))
                .toList();
    }

    @GetMapping("/unread-count")
    @Transactional(readOnly = true)
    UnreadCount unread() {
        AuthPrincipal p = CurrentUser.get();
        return new UnreadCount(repo.countByRecipientKindAndRecipientIdAndReadAtIsNull(kind(p), p.id()));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void markRead(@PathVariable UUID id) {
        AuthPrincipal p = CurrentUser.get();
        Notification n = repo.findById(id)
                .filter(x -> x.getRecipientId().equals(p.id()) && x.getRecipientKind().equals(kind(p)))
                .orElseThrow(() -> ApiException.notFound("thông báo"));
        n.markRead(clock.instant());
    }

    private static String kind(AuthPrincipal p) {
        return p.isStudent() ? NotifierImpl.STUDENT : NotifierImpl.USER;
    }
}
