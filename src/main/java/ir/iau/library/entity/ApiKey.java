
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "api_key")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ApiKey {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, unique=true, length=120)
    private String name;
    @Column(name="key_hash", nullable=false, length=128)
    private String keyHash;
    @Column(length=500)
    private String scopes;
    @Builder.Default
    @Column(nullable=false)
    private Boolean active = true;
    @Builder.Default
    @Column(name="created_at", nullable=false)
    private Instant createdAt = Instant.now();
}
