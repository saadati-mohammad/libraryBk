package ir.iau.library.controller;

import ir.iau.library.service.LoanHistoryBackfillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/migrations")
@RequiredArgsConstructor
public class LoanHistoryBackfillController {
    private final LoanHistoryBackfillService service;

    @PostMapping("/loan-items/backfill")
    public Map<String, Object> backfill() {
        return service.backfill();
    }
}
