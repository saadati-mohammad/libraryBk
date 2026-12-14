
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity @Table(name="thesis_record")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ThesisRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=400) private String title;
    @Column(length=200) private String author;
    @Column(length=200) private String advisor;
    @Column(length=120) private String degree;
    @Column(name="embargo_until") private LocalDate embargoUntil;
    @Column(length=1000) private String repositoryUrl;
}
