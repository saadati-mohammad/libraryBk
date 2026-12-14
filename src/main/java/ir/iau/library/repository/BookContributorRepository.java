package ir.iau.library.repository;
import ir.iau.library.entity.BookContributor;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BookContributorRepository extends JpaRepository<BookContributor, Long> {
    java.util.List<BookContributor> findByBookId(Long bookId);
}
