
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="acquisition_request")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AcquisitionRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=300) private String title;
    @Column(length=254) private String requestedBy;
    @Column(length=40) private String status; // REQUESTED, APPROVED, ORDERED, RECEIVED, REJECTED
    @Column(length=200) private String vendor;
    @Column(name="created_at", nullable=false) private Instant createdAt;
}
