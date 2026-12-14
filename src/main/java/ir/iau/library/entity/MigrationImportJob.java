
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="migration_import_job")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MigrationImportJob {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=40) private String source; // KOHA, EVERGREEN, EXCEL, CSV, MARC
    @Column(nullable=false, length=40) private String status; // PREVIEW, VALIDATED, IMPORTED, FAILED
    @Column(name="file_name", length=255) private String fileName;
    @Column(name="total_rows") private Integer totalRows;
    @Column(name="valid_rows") private Integer validRows;
    @Column(name="error_rows") private Integer errorRows;
    @Column(name="report_json", length=8000) private String reportJson;
    @Column(name="created_by", length=254) private String createdBy;
    @Column(name="created_at", nullable=false) private Instant createdAt;
}
