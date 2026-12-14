
package ir.iau.library.repository;
import ir.iau.library.entity.JobRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface JobRecordRepository extends JpaRepository<JobRecord, Long> {
    List<JobRecord> findTop100ByOrderByCreatedAtDesc();
}
