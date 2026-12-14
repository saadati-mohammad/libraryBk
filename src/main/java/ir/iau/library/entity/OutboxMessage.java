
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "outbox_message")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OutboxMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=80) private String channel; // EMAIL/SMS/PUSH/WEBHOOK
    @Column(nullable=false, length=254) private String recipient;
    @Column(length=200) private String subject;
    @Column(name="body", length=4000) private String body;
    @Column(nullable=false, length=30) private String status; // PENDING/SENT/FAILED
    @Column(name="attempt_count") private Integer attemptCount;
    @Column(name="last_error", length=1000) private String lastError;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="sent_at") private Instant sentAt;
}
