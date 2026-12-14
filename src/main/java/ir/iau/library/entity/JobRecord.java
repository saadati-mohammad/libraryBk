
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="job_record")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=80)
    private String type; // IMPORT, REPORT, NOTIFICATION, BACKUP
    @Column(nullable=false, length=40)
    private String status; // PENDING, RUNNING, DONE, FAILED
    @Column(length=1000)
    private String message;
    @Column(name="progress_percent")
    private Integer progressPercent;
    @Column(name="created_by", length=254)
    private String createdBy;
    @Column(name="created_at", nullable=false)
    private Instant createdAt;
    @Column(name="started_at")
    private Instant startedAt;
    @Column(name="finished_at")
    private Instant finishedAt;
}
