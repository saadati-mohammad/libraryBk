
package ir.iau.library.repository;

import ir.iau.library.entity.FineLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FineLedgerEntryRepository extends JpaRepository<FineLedgerEntry, Long> {
    List<FineLedgerEntry> findByFineIdOrderByCreatedAtAsc(Long fineId);
}
