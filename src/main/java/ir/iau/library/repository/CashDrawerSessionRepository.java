package ir.iau.library.repository;

import ir.iau.library.entity.CashDrawerSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CashDrawerSessionRepository extends JpaRepository<CashDrawerSession, Long> {
    Optional<CashDrawerSession> findFirstByClosedAtIsNullOrderByOpenedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CashDrawerSession s where s.id = :id")
    Optional<CashDrawerSession> findByIdForUpdate(@Param("id") Long id);
}
