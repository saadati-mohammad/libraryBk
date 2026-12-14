package ir.iau.library.service;

import ir.iau.library.entity.Notification;
import ir.iau.library.repository.NotificationRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    private final NotificationRepository repository;

    @Transactional
    public Notification notify(String recipientUsername, String type, String title, String body,
                               String relatedEntityType, Long relatedEntityId) {
        return repository.save(Notification.builder()
                .recipientUsername(recipientUsername)
                .type(type)
                .title(title)
                .body(body)
                .relatedEntityType(relatedEntityType)
                .relatedEntityId(relatedEntityId)
                .createdAt(Instant.now())
                .build());
    }

    /** Best-effort notification: never breaks the main business flow. */
    public void notifySafe(String recipientUsername, String type, String title, String body,
                           String relatedEntityType, Long relatedEntityId) {
        if (recipientUsername == null || recipientUsername.isBlank()) return;
        try {
            notify(recipientUsername, type, title, body, relatedEntityType, relatedEntityId);
        } catch (Exception e) {
            log.warn("Notification failed (type={}, recipient={}): {}", type, recipientUsername, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Page<Notification> list(String username, int page, int size) {
        return repository.findByRecipientUsernameOrderByCreatedAtDesc(username,
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100)));
    }

    @Transactional(readOnly = true)
    public long unreadCount(String username) {
        return repository.countByRecipientUsernameAndReadAtIsNull(username);
    }

    @Transactional
    public Notification markRead(String username, Long id) {
        Notification n = repository.findById(id).orElseThrow(() -> new EntityNotFoundException("Notification not found"));
        if (!username.equalsIgnoreCase(n.getRecipientUsername())) {
            throw new org.springframework.security.access.AccessDeniedException("Notification belongs to another user");
        }
        if (n.getReadAt() == null) n.setReadAt(Instant.now());
        return repository.save(n);
    }

    @Transactional
    public int markAllRead(String username) {
        return repository.markAllReadByUsername(username, Instant.now());
    }
}
