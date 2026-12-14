
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="subject_entity")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SubjectEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=200)
    private String name;
    @Column(length=50)
    private String scheme; // DDC, LCSH, PERSIAN
    @Column(length=100)
    private String code;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="parent_id")
    private SubjectEntity parent;
}
