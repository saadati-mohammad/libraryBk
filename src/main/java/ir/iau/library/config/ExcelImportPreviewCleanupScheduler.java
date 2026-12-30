package ir.iau.library.config;

import ir.iau.library.repository.ExcelImportPreviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExcelImportPreviewCleanupScheduler {
    private final ExcelImportPreviewRepository repository;

    /** Remove expired staged uploads and completed replay records, including their stored file bytes. */
    @Scheduled(cron = "${app.excel-import.preview-cleanup-cron:0 40 3 * * *}")
    @Transactional
    public void cleanupExpiredPreviews() {
        try {
            int deleted = repository.deleteExpired(Instant.now());
            if (deleted > 0) log.info("Removed {} expired Excel import preview(s)", deleted);
        } catch (Exception e) {
            log.error("Excel import preview cleanup failed: {}", e.getMessage(), e);
        }
    }
}
