package ir.iau.library.controller;

import ir.iau.library.dto.CreateInventorySessionRequest;
import ir.iau.library.dto.ScanInventoryBarcodeRequest;
import ir.iau.library.entity.*;
import ir.iau.library.repository.*;
import ir.iau.library.service.AuditEventService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventorySessionRepository sessionRepo;
    private final InventoryScanRepository scanRepo;
    private final BookItemRepository bookItemRepository;
    private final AuditEventService auditEventService;

    @GetMapping("/sessions")
    @Transactional(readOnly = true)
    public List<InventorySession> sessions() {
        return sessionRepo.findAllByOrderByCreatedAtDesc();
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public InventorySession create(@Valid @RequestBody CreateInventorySessionRequest body,
                                   Authentication authentication) {
        InventorySession session = sessionRepo.save(InventorySession.builder()
                .name(body.name().trim())
                .locationCode(body.locationCode() == null ? null : body.locationCode().trim())
                .status("OPEN")
                .createdBy(authentication.getName())
                .createdAt(Instant.now())
                .build());
        Map<String, Object> detail = new HashMap<>();
        detail.put("name", session.getName());
        detail.put("locationCode", session.getLocationCode());
        auditEventService.record(authentication.getName(), "INVENTORY_SESSION_CREATED",
                "InventorySession", String.valueOf(session.getId()), detail);
        return session;
    }

    @PostMapping("/sessions/{id}/scan")
    @Transactional
    public Map<String, Object> scan(@PathVariable Long id,
                                    @Valid @RequestBody ScanInventoryBarcodeRequest body,
                                    Authentication authentication) {
        InventorySession session = sessionRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Inventory session not found"));
        if (!"OPEN".equals(session.getStatus())) {
            throw new IllegalStateException("Inventory session is closed");
        }
        String barcode = body.barcode().trim();
        var item = bookItemRepository.findByBarcode(barcode);
        InventoryScan scan = scanRepo.save(InventoryScan.builder()
                .session(session)
                .barcode(barcode)
                .bookItemId(item.map(BookItem::getId).orElse(null))
                .scannedAt(Instant.now())
                .scannedBy(authentication.getName())
                .build());
        auditEventService.record(authentication.getName(), "INVENTORY_ITEM_SCANNED",
                "InventorySession", String.valueOf(session.getId()),
                Map.of("scanId", scan.getId(), "found", item.isPresent()));
        return Map.of("scanId", scan.getId(), "found", item.isPresent());
    }

    @PostMapping("/sessions/{id}/close")
    @Transactional
    public InventorySession close(@PathVariable Long id, Authentication authentication) {
        InventorySession session = sessionRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Inventory session not found"));
        if (!"OPEN".equals(session.getStatus())) {
            throw new IllegalStateException("Inventory session is already closed");
        }
        session.setStatus("CLOSED");
        session.setClosedAt(Instant.now());
        InventorySession saved = sessionRepo.save(session);
        auditEventService.record(authentication.getName(), "INVENTORY_SESSION_CLOSED",
                "InventorySession", String.valueOf(saved.getId()),
                Map.of("scanCount", scanRepo.countBySessionId(saved.getId())));
        return saved;
    }

    @GetMapping("/sessions/{id}/report")
    @Transactional(readOnly = true)
    public Map<String, Object> report(@PathVariable Long id) {
        InventorySession session = sessionRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Inventory session not found"));
        List<InventoryScan> scans = scanRepo.findBySessionId(id);
        long found = scans.stream().filter(scan -> scan.getBookItemId() != null).count();
        long unknown = scans.size() - found;
        return Map.of("session", session, "totalScans", scans.size(),
                "foundItems", found, "unknownBarcodes", unknown, "scans", scans);
    }
}
