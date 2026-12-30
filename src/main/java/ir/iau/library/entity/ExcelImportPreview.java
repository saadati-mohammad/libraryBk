package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "excel_import_preview",
        uniqueConstraints = @UniqueConstraint(name = "uq_excel_import_preview_token", columnNames = "preview_token"),
        indexes = {
                @Index(name = "idx_excel_import_preview_owner", columnList = "created_by, status"),
                @Index(name = "idx_excel_import_preview_expiry", columnList = "expires_at")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExcelImportPreview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "preview_token", nullable = false, length = 36, unique = true)
    private String previewToken;

    @Column(name = "import_type", nullable = false, length = 16)
    private String importType;

    @Column(name = "file_name", length = 255)
    private String fileName;

    @Column(name = "file_sha256", nullable = false, length = 64)
    private String fileSha256;

    @Lob
    @Column(name = "file_content", nullable = false)
    private byte[] fileContent;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "created_by", nullable = false, length = 254)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Lob
    @Column(name = "result_json")
    private String resultJson;

    @Column(name = "committed_at")
    private Instant committedAt;
}
