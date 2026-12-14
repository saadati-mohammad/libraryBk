
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="offline_sync_batch")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OfflineSyncBatch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="device_id", length=120) private String deviceId;
    @Column(nullable=false, length=40) private String status; // RECEIVED, APPLIED, CONFLICT, FAILED
    @Column(name="payload_json", length=8000) private String payloadJson;
    @Column(name="result_json", length=8000) private String resultJson;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="applied_at") private Instant appliedAt;
}
