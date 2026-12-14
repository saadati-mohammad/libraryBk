package ir.iau.library.repository;
import ir.iau.library.entity.Author;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AuthorRepository extends JpaRepository<Author, Long> {
    java.util.List<Author> findByNameContainingIgnoreCase(String name);
}
