package ir.iau.library.repository;

import ir.iau.library.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findByRecipientUsernameOrderByCreatedAtDesc(String recipientUsername, Pageable pageable);
    long countByRecipientUsernameAndReadAtIsNull(String recipientUsername);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("UPDATE Notification n SET n.readAt = :readAt WHERE n.recipientUsername = :username AND n.readAt IS NULL")
    int markAllReadByUsername(@org.springframework.data.repository.query.Param("username") String username,
                              @org.springframework.data.repository.query.Param("readAt") java.time.Instant readAt);
}
