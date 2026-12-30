package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "inventory_snapshot_item",
        uniqueConstraints = @UniqueConstraint(name = "uq_inventory_snapshot_item",
                columnNames = {"session_id", "book_item_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventorySnapshotItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private InventorySession session;

    @Column(name = "book_item_id", nullable = false)
    private Long bookItemId;

    @Column(nullable = false, length = 64)
    private String barcode;

    @Column(name = "expected_status", nullable = false, length = 32)
    private String expectedStatus;

    @Column(name = "expected_location_code", length = 120)
    private String expectedLocationCode;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;
}
