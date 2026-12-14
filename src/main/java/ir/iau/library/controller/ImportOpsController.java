package ir.iau.library.controller;

import ir.iau.library.service.IdempotencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/import")
@RequiredArgsConstructor
public class ImportOpsController {
    private final IdempotencyService idempotencyService;

    @PostMapping("/preview-token")
    public Map<String, String> previewToken() {
        // Stable preview token/idempotency key for import workflows (client sends it back on confirm).
        return Map.of("previewToken", UUID.randomUUID().toString());
    }
}
