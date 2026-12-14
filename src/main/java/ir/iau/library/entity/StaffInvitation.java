
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="staff_invitation")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class StaffInvitation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=254)
    private String email;
    @Column(nullable=false, length=40)
    private String role;
    @Column(nullable=false, unique=true, length=120)
    private String token;
    @Column(name="expires_at", nullable=false)
    private Instant expiresAt;
    @Column(name="accepted_at")
    private Instant acceptedAt;
    @Column(name="created_at", nullable=false)
    private Instant createdAt;
}
