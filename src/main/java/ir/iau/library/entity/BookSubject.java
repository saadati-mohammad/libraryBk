
package ir.iau.library.entity;
import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="book_subject")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BookSubject {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name="book_id", nullable=false)
    private Book book;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name="subject_id", nullable=false)
    private SubjectEntity subject;
}
