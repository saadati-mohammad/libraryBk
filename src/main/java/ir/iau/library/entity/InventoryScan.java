
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="inventory_scan")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class InventoryScan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="session_id", nullable=false)
    private InventorySession session;
    @Column(nullable=false, length=120) private String barcode;
    @Column(name="book_item_id") private Long bookItemId;
    @Column(name="scanned_at", nullable=false) private Instant scannedAt;
    @Column(name="scanned_by", length=254) private String scannedBy;
}
