
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="shelf_location")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ShelfLocation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name="branch_id")
    private LibraryBranch branch;
    @Column(nullable=false, length=120)
    private String code;
    @Column(length=120) private String section;
    @Column(length=120) private String shelf;
    @Column(length=40) private String rowLabel;
    @Column(length=40) private String columnLabel;
}
