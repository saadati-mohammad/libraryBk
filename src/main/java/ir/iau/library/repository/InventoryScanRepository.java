package ir.iau.library.repository;

import ir.iau.library.entity.InventoryScan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InventoryScanRepository extends JpaRepository<InventoryScan, Long> {
    List<InventoryScan> findBySessionIdOrderByScannedAtAsc(Long sessionId);
    List<InventoryScan> findBySessionId(Long sessionId);
    Optional<InventoryScan> findBySessionIdAndBarcode(Long sessionId, String barcode);
    boolean existsBySessionIdAndBarcode(Long sessionId, String barcode);
    long countBySessionId(Long sessionId);
}
