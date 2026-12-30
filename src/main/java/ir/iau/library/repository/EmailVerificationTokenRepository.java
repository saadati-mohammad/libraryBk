package ir.iau.library.repository;

import ir.iau.library.entity.EmailVerificationToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select token from EmailVerificationToken token where token.tokenHash = :tokenHash")
    Optional<EmailVerificationToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    Optional<EmailVerificationToken> findTopByEmailIgnoreCaseAndCreatedAtAfterOrderByCreatedAtDesc(
            String email, Instant createdAt);

    boolean existsByEmailIgnoreCaseAndUsedAtAfterAndExpiresAtAfter(
            String email, Instant verifiedAfter, Instant now);

    void deleteByEmailIgnoreCaseAndUsedAtIsNullAndIdNot(String email, Long id);

    void deleteByEmailIgnoreCase(String email);

    void deleteByExpiresAtBefore(Instant now);
}
