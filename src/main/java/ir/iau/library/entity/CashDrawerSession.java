
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="cash_drawer_session")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CashDrawerSession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name="opened_by", length=254) private String openedBy;
    @Column(name="closed_by", length=254) private String closedBy;
    @Column(name="opened_at", nullable=false) private Instant openedAt;
    @Column(name="closed_at") private Instant closedAt;
    @Column(name="opening_amount") private Integer openingAmount;
    @Column(name="closing_amount") private Integer closingAmount;
    @Column(length=500) private String note;
}
