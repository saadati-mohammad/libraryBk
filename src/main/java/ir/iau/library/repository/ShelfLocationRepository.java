
package ir.iau.library.repository;
import ir.iau.library.entity.ShelfLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ShelfLocationRepository extends JpaRepository<ShelfLocation, Long> {
    List<ShelfLocation> findByBranchId(Long branchId);
}
