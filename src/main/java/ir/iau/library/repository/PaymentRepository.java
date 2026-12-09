package ir.iau.library.repository;

import ir.iau.library.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByPersonIdOrderByCreatedAtDesc(Long personId);
    List<Payment> findByFineIdOrderByCreatedAtDesc(Long fineId);
}
