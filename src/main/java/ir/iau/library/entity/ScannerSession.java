
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="scanner_session")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ScannerSession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="session_token", nullable=false, unique=true, length=120)
    private String sessionToken;
    @Column(name="user_id", length=120)
    private String userId;
    @Column(name="created_at", nullable=false)
    private Instant createdAt;
    @Column(name="expires_at", nullable=false)
    private Instant expiresAt;
    @Column(name="revoked_at")
    private Instant revokedAt;
}
