
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="library_branch")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LibraryBranch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, unique=true, length=120)
    private String code;
    @Column(nullable=false, length=200)
    private String name;
    @Column(length=500)
    private String address;
    @Column(length=200)
    private String hours;
    @Builder.Default
    @Column(nullable=false)
    private Boolean active = true;
}
