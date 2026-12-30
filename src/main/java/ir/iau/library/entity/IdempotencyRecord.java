
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "idempotency_record", uniqueConstraints = @UniqueConstraint(columnNames = {"scope", "idempotency_key"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class IdempotencyRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "scope", nullable = false, length = 80)
    private String scope;
    @Column(name = "idempotency_key", nullable = false, length = 120)
    private String key;
    @Column(name = "request_fingerprint", length = 64)
    private String requestFingerprint;
    @Column(name = "response_body", length = 4000)
    private String responseBody;
    @Column(name = "status_code")
    private Integer statusCode;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
