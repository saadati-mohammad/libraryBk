
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="author")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Author {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, length=200)
    private String name;
    @Column(length=200)
    private String sortName;
    @Column(length=100)
    private String authorityRef;
}
