package ir.iau.library.repository;

import ir.iau.library.entity.ExcelImportPreview;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

import java.util.Optional;

public interface ExcelImportPreviewRepository extends JpaRepository<ExcelImportPreview, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select preview from ExcelImportPreview preview where preview.previewToken = :token and preview.createdBy = :owner")
    Optional<ExcelImportPreview> findForOwnerForUpdate(@Param("token") String token,
                                                       @Param("owner") String owner);

    long countByCreatedByAndStatusAndExpiresAtAfter(String createdBy, String status, Instant now);

    @Modifying
    @Query("delete from ExcelImportPreview preview where preview.expiresAt < :before")
    int deleteExpired(@Param("before") Instant before);
}
