package ir.iau.library.controller;

import ir.iau.library.entity.AuditEvent;
import ir.iau.library.service.AuditEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/audit-events")
@RequiredArgsConstructor
public class AuditEventController {
    private final AuditEventService service;

    @GetMapping
    public Page<AuditEvent> list(@RequestParam(required = false) String entityType,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        return service.list(entityType, page, size);
    }
}
