package ir.iau.library.repository;
import ir.iau.library.entity.BookSubject;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BookSubjectRepository extends JpaRepository<BookSubject, Long> {
    java.util.List<BookSubject> findByBookId(Long bookId);
}
