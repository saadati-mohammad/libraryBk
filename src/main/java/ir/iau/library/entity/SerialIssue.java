
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity @Table(name="serial_issue")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SerialIssue {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=300) private String title;
    @Column(length=80) private String issn;
    @Column(name="issue_label", length=120) private String issueLabel;
    @Column(name="expected_date") private LocalDate expectedDate;
    @Column(name="received_date") private LocalDate receivedDate;
    @Column(length=40) private String status; // EXPECTED, RECEIVED, CLAIMED, BOUND
}
