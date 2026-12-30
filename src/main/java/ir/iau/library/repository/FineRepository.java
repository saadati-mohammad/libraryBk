package ir.iau.library.repository;

import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FineRepository extends JpaRepository<Fine, Long> {
    List<Fine> findByPersonIdOrderByCreatedAtDesc(Long personId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Fine> findByLoanIdOrderByCreatedAtDesc(Long loanId);
    Page<Fine> findByStatus(FineStatus status, Pageable pageable);
    Page<Fine> findByStatusIn(Collection<FineStatus> statuses, Pageable pageable);
    Page<Fine> findAllByOrderByCreatedAtDesc(Pageable pageable);
    boolean existsByLoanIdAndStatus(Long loanId, FineStatus status);
    long countByStatus(FineStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Fine f join fetch f.person where f.id = :id")
    Optional<Fine> findByIdForUpdate(@Param("id") Long id);

    @Query("select coalesce(sum(f.amount), 0) from Fine f")
    Long sumTotalAmount();

    @Query("select coalesce(sum(f.amount - f.paidAmount), 0) from Fine f where f.status in :statuses")
    Long sumOutstandingAmount(@Param("statuses") Collection<FineStatus> statuses);

    @Query("select coalesce(sum(f.amount - f.paidAmount), 0) from Fine f where f.status = :status")
    Long sumBalanceByStatus(@Param("status") FineStatus status);
}
