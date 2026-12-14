
package ir.iau.library.repository;
import ir.iau.library.entity.StaffInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface StaffInvitationRepository extends JpaRepository<StaffInvitation, Long> {
    Optional<StaffInvitation> findByToken(String token);
}
