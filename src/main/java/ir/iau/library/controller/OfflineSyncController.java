package ir.iau.library.controller;

import ir.iau.library.entity.OfflineSyncBatch;
import ir.iau.library.repository.OfflineSyncBatchRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Read-only access to historical batches.
 *
 * <p>There is no transaction dispatcher or conflict resolver yet. Accepting arbitrary
 * payloads and marking them APPLIED would falsely claim that circulation data was changed,
 * so new submissions fail closed until the complete processor is implemented.
 */
@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
public class OfflineSyncController {
    private final OfflineSyncBatchRepository repo;

    @PostMapping("/batches")
    public ResponseEntity<Map<String, String>> submit() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(Map.of(
                "code", "OFFLINE_SYNC_NOT_IMPLEMENTED",
                "message", "Offline sync is disabled until transaction processing and conflict resolution are available."));
    }

    @GetMapping("/batches/{id}")
    public OfflineSyncBatch get(@PathVariable Long id) {
        OfflineSyncBatch batch = repo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Batch not found"));
        if ("APPLIED".equalsIgnoreCase(batch.getStatus())
                && "{\"applied\":true,\"conflicts\":[]}".equals(batch.getResultJson())) {
            // Previous scaffold wrote a success placeholder without applying any transaction.
            // Never expose that historical placeholder as a verified success.
            batch.setStatus("UNVERIFIED_LEGACY");
            batch.setAppliedAt(null);
            batch.setResultJson("{\"verified\":false,\"reason\":\"Legacy placeholder; application was not performed.\"}");
        }
        return batch;
    }
}
