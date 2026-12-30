package ir.iau.library.repository;

import ir.iau.library.entity.FineLedgerEntry;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FineLedgerEntryRepository extends JpaRepository<FineLedgerEntry, Long> {
    List<FineLedgerEntry> findByFineIdOrderByCreatedAtAsc(Long fineId);
    boolean existsByFineId(Long fineId);
    boolean existsByReversesEntryId(Long reversesEntryId);
    boolean existsBySourceKey(String sourceKey);
    Optional<FineLedgerEntry> findBySourceKey(String sourceKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select entry from FineLedgerEntry entry join fetch entry.fine where entry.id = :id")
    Optional<FineLedgerEntry> findByIdForUpdate(@Param("id") Long id);
}
