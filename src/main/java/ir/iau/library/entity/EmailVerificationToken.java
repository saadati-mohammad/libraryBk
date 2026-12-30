
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="email_verification_token")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmailVerificationToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=254)
    private String email;
    // Store only a one-way digest; the raw verification capability is emailed once.
    @Column(name="token", nullable=false, unique=true, length=120)
    private String tokenHash;
    @Column(name="expires_at", nullable=false)
    private Instant expiresAt;
    @Column(name="used_at")
    private Instant usedAt;
    @Column(name="created_at", nullable=false)
    private Instant createdAt;
}
