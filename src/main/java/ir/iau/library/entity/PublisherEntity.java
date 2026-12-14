
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="publisher_entity")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PublisherEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false, unique=true, length=200)
    private String name;
    @Column(length=200)
    private String place;
}
