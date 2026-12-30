package ir.iau.library.repository;

import ir.iau.library.entity.StaffInvitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface StaffInvitationRepository extends JpaRepository<StaffInvitation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invitation from StaffInvitation invitation where invitation.tokenHash = :tokenHash")
    Optional<StaffInvitation> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    Optional<StaffInvitation> findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
            String email, Instant createdAt);

    void deleteByEmailIgnoreCaseAndAcceptedAtIsNullAndIdNot(String email, Long id);

    void deleteByExpiresAtBefore(Instant now);
}
