
package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "fine_ledger_entry")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FineLedgerEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fine_id", nullable = false)
    private Fine fine;

    @Column(name = "entry_type", nullable = false, length = 40)
    private String entryType; // CHARGE, PAYMENT, WAIVER, REVERSAL, ADJUSTMENT

    @Column(nullable = false)
    private Integer amount; // positive for charge, negative for credit

    @Column(name = "balance_after")
    private Integer balanceAfter;

    @Column(length = 500)
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by", length = 254)
    private String createdBy;

    @Column(name = "reverses_entry_id")
    private Long reversesEntryId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @Column(name = "source_key", length = 120, unique = true)
    private String sourceKey;
}
