package ir.iau.library.repository;

import ir.iau.library.entity.Work;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WorkRepository extends JpaRepository<Work, Long> {
    Optional<Work> findFirstByNormalizedTitleIgnoreCase(String normalizedTitle);

    @Query("SELECT w FROM Work w WHERE " +
            "LOWER(w.title) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "OR LOWER(w.normalizedTitle) LIKE LOWER(CONCAT('%', :q, '%')) " +
            "OR LOWER(COALESCE(w.subject, '')) LIKE LOWER(CONCAT('%', :q, '%'))")
    Page<Work> search(@Param("q") String q, Pageable pageable);
}
