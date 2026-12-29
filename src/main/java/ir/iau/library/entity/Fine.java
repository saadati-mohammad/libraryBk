package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "fine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Fine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "person_id", nullable = false)
    private Person person;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id")
    private BookLoan loan;

    @Column(nullable = false)
    private Integer amount;

    @Builder.Default
    @Column(name = "paid_amount", nullable = false)
    private Integer paidAmount = 0;

    @Column(nullable = false, length = 16)
    private String currency;

    @Column(nullable = false, length = 255)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private FineStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "waived_at")
    private Instant waivedAt;

    @Column(name = "waived_reason", length = 500)
    private String waivedReason;

    @Column(length = 1000)
    private String note;

    /** Optimistic lock to prevent lost updates on concurrent pay/waive operations. */
    @Version
    private Long version;

    @Transient
    public int outstandingAmount() {
        if (status == FineStatus.WAIVED) {
            return 0;
        }
        int total = amount == null ? 0 : amount;
        int paid = paidAmount == null ? 0 : paidAmount;
        return Math.max(0, total - paid);
    }
}
