package ir.iau.library.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.iau.library.dto.CreateInventorySessionRequest;
import ir.iau.library.dto.ScanInventoryBarcodeRequest;
import ir.iau.library.entity.*;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import ir.iau.library.repository.*;
import ir.iau.library.service.AuditEventService;
import ir.iau.library.service.IdempotencyService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventorySessionRepository sessionRepo;
    private final InventoryScanRepository scanRepo;
    private final InventorySnapshotItemRepository snapshotRepo;
    private final BookItemRepository bookItemRepository;
    private final AuditEventService auditEventService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    @GetMapping("/sessions")
    @Transactional(readOnly = true)
    public List<InventorySession> sessions() {
        return sessionRepo.findAllByOrderByCreatedAtDesc();
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public InventorySession create(@Valid @RequestBody CreateInventorySessionRequest body,
                                   @RequestHeader(name = "Idempotency-Key") String rawKey,
                                   Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "inventory:create:" + actorScope(authentication);
        String location = normalize(body.locationCode());
        String name = body.name().trim();
        String fingerprint = idempotencyService.fingerprint("create-inventory", name, location);
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return sessionRepo.findById(parseId(record))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            "The original inventory session no longer exists"));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        Instant now = Instant.now();
        InventorySession session = sessionRepo.save(InventorySession.builder()
                .name(name)
                .locationCode(location)
                .status("OPEN")
                .createdBy(authentication.getName())
                .createdAt(now)
                .build());

        List<BookItem> expectedItems = bookItemRepository.findActiveForInventorySnapshot(location);
        List<InventorySnapshotItem> snapshot = expectedItems.stream()
                .map(item -> InventorySnapshotItem.builder()
                        .session(session)
                        .bookItemId(item.getId())
                        .barcode(item.getBarcode())
                        .expectedStatus(item.getStatus().name())
                        .expectedLocationCode(item.getLocationCode())
                        .capturedAt(now)
                        .build())
                .toList();
        snapshotRepo.saveAll(snapshot);

        Map<String, Object> detail = new HashMap<>();
        detail.put("name", session.getName());
        detail.put("locationCode", session.getLocationCode());
        detail.put("expectedItems", snapshot.size());
        auditEventService.record(authentication.getName(), "INVENTORY_SESSION_CREATED",
                "InventorySession", String.valueOf(session.getId()), detail);
        idempotencyService.complete(reservation, HttpStatus.CREATED.value(), String.valueOf(session.getId()));
        return session;
    }

    private static String requireKey(String rawKey) {
        String key = rawKey == null ? "" : rawKey.trim();
        if (key.isBlank() || key.length() > 120) {
            throw new IllegalArgumentException("Idempotency-Key must contain 1 to 120 characters");
        }
        return key;
    }

    private static String actorScope(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new org.springframework.security.access.AccessDeniedException("Authenticated actor is required");
        }
        return UUID.nameUUIDFromBytes(authentication.getName().getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static void assertReplayMatches(IdempotencyRecord record, String fingerprint) {
        if (record.getRequestFingerprint() == null || !fingerprint.equals(record.getRequestFingerprint())
                || record.getStatusCode() == null || record.getStatusCode() == 0
                || "PENDING".equals(record.getResponseBody())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The previous inventory request cannot be safely replayed");
        }
    }

    private static Long parseId(IdempotencyRecord record) {
        try {
            return Long.parseLong(record.getResponseBody());
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The stored inventory session response cannot be replayed", e);
        }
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
        Optional<InventoryScan> previous = scanRepo.findBySessionIdAndBarcode(id, barcode);
        if (previous.isPresent()) {
            return scanResult(previous.get(), previous.get().getBookItemId() != null, true);
        }

        Optional<BookItem> item = bookItemRepository.findByBarcode(barcode);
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
        return scanResult(scan, item.isPresent(), false);
    }

    private static Map<String, Object> scanResult(InventoryScan scan, boolean found, boolean duplicate) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("scanId", scan.getId());
        result.put("found", found);
        result.put("duplicate", duplicate);
        result.put("barcode", scan.getBarcode());
        return result;
    }

    @PostMapping("/sessions/{id}/close")
    @Transactional
    public InventorySession close(@PathVariable Long id, Authentication authentication) {
        InventorySession session = sessionRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Inventory session not found"));
        if (!"OPEN".equals(session.getStatus())) {
            // A retry after a response loss returns the already-closed session.
            return session;
        }
        session.setStatus("CLOSED");
        session.setClosedAt(Instant.now());
        InventorySession saved = sessionRepo.save(session);
        Map<String, Object> frozenReport = report(saved.getId());
        try {
            saved.setReportJson(objectMapper.writeValueAsString(frozenReport));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Inventory reconciliation report could not be frozen", e);
        }
        sessionRepo.save(saved);
        Map<String, Object> audit = new LinkedHashMap<>(reconciliationCounts(saved.getId()));
        audit.put("reportFrozen", true);
        auditEventService.record(authentication.getName(), "INVENTORY_SESSION_CLOSED",
                "InventorySession", String.valueOf(saved.getId()), audit);
        return saved;
    }

    @GetMapping("/sessions/{id}/report")
    @Transactional(readOnly = true)
    public Map<String, Object> report(@PathVariable Long id) {
        InventorySession session = sessionRepo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Inventory session not found"));
        if ("CLOSED".equals(session.getStatus()) && session.getReportJson() != null
                && !session.getReportJson().isBlank()) {
            try {
                return objectMapper.readValue(session.getReportJson(), new TypeReference<Map<String, Object>>() {});
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new IllegalStateException("Stored inventory report is corrupt", e);
            }
        }
        List<InventorySnapshotItem> expected = snapshotRepo.findBySessionIdOrderByBarcodeAsc(id);
        List<InventoryScan> scans = scanRepo.findBySessionIdOrderByScannedAtAsc(id);

        Set<Long> expectedIds = expected.stream().map(InventorySnapshotItem::getBookItemId)
                .collect(Collectors.toSet());
        Set<Long> scannedIds = scans.stream().map(InventoryScan::getBookItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> foundExpected = new HashSet<>(expectedIds);
        foundExpected.retainAll(scannedIds);

        List<InventorySnapshotItem> missing = expected.stream()
                .filter(item -> !scannedIds.contains(item.getBookItemId())).toList();
        List<InventoryScan> unexpected = scans.stream()
                .filter(scan -> scan.getBookItemId() != null && !expectedIds.contains(scan.getBookItemId()))
                .toList();

        List<BookItem> current = bookItemRepository.findAllById(expectedIds);
        Map<Long, BookItem> currentById = current.stream()
                .collect(Collectors.toMap(BookItem::getId, Function.identity()));
        List<Map<String, Object>> changedItems = new ArrayList<>();
        for (InventorySnapshotItem snapshot : expected) {
            BookItem now = currentById.get(snapshot.getBookItemId());
            if (now == null || !Objects.equals(snapshot.getExpectedStatus(), now.getStatus().name())
                    || !Objects.equals(snapshot.getExpectedLocationCode(), now.getLocationCode())
                    || !Boolean.TRUE.equals(now.getActive())) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("bookItemId", snapshot.getBookItemId());
                row.put("barcode", snapshot.getBarcode());
                row.put("expectedStatus", snapshot.getExpectedStatus());
                row.put("currentStatus", now == null ? "DELETED_OR_UNAVAILABLE" : now.getStatus().name());
                row.put("expectedLocationCode", snapshot.getExpectedLocationCode());
                row.put("currentLocationCode", now == null ? null : now.getLocationCode());
                changedItems.add(row);
            }
        }

        long found = scans.stream().filter(scan -> scan.getBookItemId() != null).count();
        long unknown = scans.size() - found;
        List<Map<String, Object>> scanRows = scans.stream().map(scan -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", scan.getId());
            row.put("barcode", scan.getBarcode());
            row.put("bookItemId", scan.getBookItemId());
            row.put("scannedAt", scan.getScannedAt());
            row.put("scannedBy", scan.getScannedBy());
            row.put("expected", scan.getBookItemId() != null && expectedIds.contains(scan.getBookItemId()));
            return row;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("session", session);
        result.put("totalScans", scans.size());
        result.put("foundItems", found);
        result.put("unknownBarcodes", unknown);
        result.put("expectedItems", expected.size());
        result.put("foundExpectedItems", foundExpected.size());
        result.put("missingItems", missing.stream().map(InventoryController::snapshotRow).toList());
        result.put("unexpectedItems", unexpected.stream().map(InventoryController::scanRow).toList());
        result.put("changedItems", changedItems);
        result.put("scans", scanRows);
        return result;
    }

    private Map<String, Object> reconciliationCounts(Long sessionId) {
        List<InventorySnapshotItem> expected = snapshotRepo.findBySessionIdOrderByBarcodeAsc(sessionId);
        List<InventoryScan> scans = scanRepo.findBySessionIdOrderByScannedAtAsc(sessionId);
        Set<Long> expectedIds = expected.stream().map(InventorySnapshotItem::getBookItemId).collect(Collectors.toSet());
        Set<Long> scannedIds = scans.stream().map(InventoryScan::getBookItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        long missing = expected.stream().filter(item -> !scannedIds.contains(item.getBookItemId())).count();
        long unexpected = scans.stream().filter(scan -> scan.getBookItemId() != null && !expectedIds.contains(scan.getBookItemId())).count();
        long unknown = scans.stream().filter(scan -> scan.getBookItemId() == null).count();
        return Map.of("expectedItems", expected.size(), "scannedRows", scans.size(),
                "missingItems", missing, "unexpectedItems", unexpected, "unknownBarcodes", unknown);
    }

    private static Map<String, Object> snapshotRow(InventorySnapshotItem item) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("bookItemId", item.getBookItemId());
        row.put("barcode", item.getBarcode());
        row.put("expectedStatus", item.getExpectedStatus());
        row.put("expectedLocationCode", item.getExpectedLocationCode());
        return row;
    }

    private static Map<String, Object> scanRow(InventoryScan scan) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("scanId", scan.getId());
        row.put("barcode", scan.getBarcode());
        row.put("bookItemId", scan.getBookItemId());
        row.put("scannedAt", scan.getScannedAt());
        return row;
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
