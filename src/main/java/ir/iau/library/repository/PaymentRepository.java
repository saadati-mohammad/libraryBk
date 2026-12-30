package ir.iau.library.repository;

import ir.iau.library.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByPersonIdOrderByCreatedAtDesc(Long personId);
    List<Payment> findByFineIdOrderByCreatedAtDesc(Long fineId);
    List<Payment> findByFineIdOrderByCreatedAtAsc(Long fineId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select payment from Payment payment join fetch payment.fine where payment.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);
}
