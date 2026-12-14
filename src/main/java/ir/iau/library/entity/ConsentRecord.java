
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="consent_record")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ConsentRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(length=254) private String email;
    @Column(name="consent_type", nullable=false, length=80) private String consentType; // TERMS, PRIVACY
    @Column(nullable=false, length=40) private String version;
    @Column(name="accepted_at", nullable=false) private Instant acceptedAt;
    @Column(name="ip_address", length=80) private String ipAddress;
}
