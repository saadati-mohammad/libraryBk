package ir.iau.library.controller;

import ir.iau.library.dto.FineLedgerEntryDto;
import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.service.FineLedgerService;
import ir.iau.library.service.IdempotencyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/fines")
@RequiredArgsConstructor
public class FineLedgerController {
    private final FineLedgerService ledgerService;
    private final IdempotencyService idempotencyService;

    @GetMapping("/{id}/ledger")
    public List<FineLedgerEntryDto> ledger(@PathVariable Long id) {
        return ledgerService.forFine(id);
    }

    @GetMapping("/ledger/backfill/preview")
    public FineLedgerService.BackfillResult previewLegacyBackfill(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int limit) {
        return ledgerService.previewLegacyBackfill(page, limit);
    }

    @PostMapping("/ledger/backfill")
    public FineLedgerService.BackfillResult backfillLegacy(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int limit,
            Authentication authentication) {
        return ledgerService.backfillLegacy(page, limit, authentication.getName());
    }

    @PostMapping("/{fineId}/ledger/adjustments")
    @Transactional
    public FineLedgerEntryDto adjust(@PathVariable Long fineId,
            @Valid @RequestBody AdjustmentRequest request,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "fine:ledger:adjust:" + fineId + ":" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(
                "adjust", String.valueOf(fineId), String.valueOf(request.amount()), request.reason());
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return ledgerService.getEntry(parseId(record));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        FineLedgerEntryDto result = ledgerService.adjust(fineId, request.amount(), request.reason(),
                authentication.getName());
        idempotencyService.complete(reservation, HttpStatus.CREATED.value(), String.valueOf(result.id()));
        return result;
    }

    @PostMapping("/{fineId}/ledger/{entryId}/reverse")
    @Transactional
    public FineLedgerEntryDto reverse(@PathVariable Long fineId, @PathVariable Long entryId,
            @Valid @RequestBody ReverseRequest request,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "fine:ledger:reverse:" + entryId + ":" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(
                "reverse", String.valueOf(fineId), String.valueOf(entryId), request.reason());
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return ledgerService.getEntry(parseId(record));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        FineLedgerEntryDto result = ledgerService.reverse(fineId, entryId,
                request.reason(), authentication.getName());
        idempotencyService.complete(reservation, HttpStatus.CREATED.value(), String.valueOf(result.id()));
        return result;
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
                    "The previous fine ledger request cannot be safely replayed");
        }
    }

    private static Long parseId(IdempotencyRecord record) {
        try {
            return Long.parseLong(record.getResponseBody());
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The stored idempotency response cannot be replayed", e);
        }
    }

    public record AdjustmentRequest(
            @NotNull Integer amount,
            @NotBlank @Size(max = 500) String reason) {}

    public record ReverseRequest(
            @NotBlank @Size(max = 500) String reason) {}
}
