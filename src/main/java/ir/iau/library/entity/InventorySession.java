
package ir.iau.library.entity;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="inventory_session")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class InventorySession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=200) private String name;
    @Column(name="location_code", length=120) private String locationCode;
    @Column(nullable=false, length=40) private String status; // OPEN, CLOSED
    @Column(name="created_by", length=254) private String createdBy;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="closed_at") private Instant closedAt;
    /** Frozen reconciliation report captured when the inventory session is closed. */
    @JsonIgnore
    @Lob
    @Column(name = "report_json")
    private String reportJson;

}
