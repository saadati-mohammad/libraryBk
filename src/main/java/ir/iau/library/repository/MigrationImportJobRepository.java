
package ir.iau.library.repository;
import ir.iau.library.entity.MigrationImportJob;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MigrationImportJobRepository extends JpaRepository<MigrationImportJob, Long> {}
