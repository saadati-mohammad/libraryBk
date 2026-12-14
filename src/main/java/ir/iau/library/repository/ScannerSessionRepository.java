
package ir.iau.library.repository;
import ir.iau.library.entity.ScannerSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ScannerSessionRepository extends JpaRepository<ScannerSession, Long> {
    Optional<ScannerSession> findBySessionToken(String token);
}
