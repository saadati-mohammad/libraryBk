
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="book_contributor")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BookContributor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name="book_id", nullable=false)
    private Book book;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name="author_id", nullable=false)
    private Author author;
    @Column(nullable=false, length=40)
    private String role; // AUTHOR, TRANSLATOR, EDITOR, ILLUSTRATOR
    @Column(name="ord")
    private Integer order;
}
