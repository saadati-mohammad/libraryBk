
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="two_factor_secret")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TwoFactorSecret {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="person_id", nullable=false, unique=true)
    private Long personId;
    @Column(nullable=false, length=200)
    private String secret;
    @Builder.Default
    @Column(nullable=false)
    private Boolean enabled = false;
    @Column(name="recovery_codes", length=2000)
    private String recoveryCodes; // comma-separated hashed codes
    @Column(name="created_at", nullable=false)
    private Instant createdAt;
}
