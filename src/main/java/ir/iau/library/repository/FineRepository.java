package ir.iau.library.repository;

import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FineRepository extends JpaRepository<Fine, Long> {
    List<Fine> findByPersonIdOrderByCreatedAtDesc(Long personId);
    Page<Fine> findByStatus(FineStatus status, Pageable pageable);
    Page<Fine> findAllByOrderByCreatedAtDesc(Pageable pageable);
    boolean existsByLoanIdAndStatus(Long loanId, FineStatus status);
    long countByStatus(FineStatus status);
}
