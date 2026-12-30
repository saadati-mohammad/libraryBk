package ir.iau.library.repository;

import ir.iau.library.entity.InventorySnapshotItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InventorySnapshotItemRepository extends JpaRepository<InventorySnapshotItem, Long> {
    List<InventorySnapshotItem> findBySessionIdOrderByBarcodeAsc(Long sessionId);
    long countBySessionId(Long sessionId);
}
