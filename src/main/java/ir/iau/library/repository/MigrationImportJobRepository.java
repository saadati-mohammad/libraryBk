package ir.iau.library.repository;

import ir.iau.library.entity.MigrationImportJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MigrationImportJobRepository extends JpaRepository<MigrationImportJob, Long> {
    List<MigrationImportJob> findTop100ByOrderByCreatedAtDesc();
}
