
package ir.iau.library.repository;
import ir.iau.library.entity.InventoryScan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface InventoryScanRepository extends JpaRepository<InventoryScan, Long> {
    List<InventoryScan> findBySessionId(Long sessionId);
    long countBySessionId(Long sessionId);
}
