
package ir.iau.library.repository;
import ir.iau.library.entity.TwoFactorSecret;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface TwoFactorSecretRepository extends JpaRepository<TwoFactorSecret, Long> {
    Optional<TwoFactorSecret> findByPersonId(Long personId);
}
