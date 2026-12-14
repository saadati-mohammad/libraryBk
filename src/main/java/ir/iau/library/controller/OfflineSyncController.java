
package ir.iau.library.controller;
import ir.iau.library.entity.OfflineSyncBatch;
import ir.iau.library.repository.OfflineSyncBatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
public class OfflineSyncController {
    private final OfflineSyncBatchRepository repo;

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OfflineSyncBatch submit(@RequestBody Map<String,Object> body) {
        OfflineSyncBatch b = OfflineSyncBatch.builder()
                .deviceId(String.valueOf(body.getOrDefault("deviceId","unknown")))
                .status("RECEIVED")
                .payloadJson(String.valueOf(body.getOrDefault("transactions","[]")))
                .createdAt(Instant.now())
                .build();
        // Mark as APPLIED placeholder; real conflict resolution would inspect each tx.
        b.setStatus("APPLIED");
        b.setAppliedAt(Instant.now());
        b.setResultJson("{\"applied\":true,\"conflicts\":[]}");
        return repo.save(b);
    }

    @GetMapping("/batches/{id}")
    public OfflineSyncBatch get(@PathVariable Long id) {
        return repo.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Batch not found"));
    }
}
