package ir.iau.library.controller;

import ir.iau.library.dto.ReservationDto;
import ir.iau.library.entity.Reservation;
import ir.iau.library.service.EntityMapper;
import ir.iau.library.service.ReservationService;
import ir.iau.library.service.IdempotencyService;
import ir.iau.library.entity.IdempotencyRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;
    private final EntityMapper entityMapper;
    private final IdempotencyService idempotencyService;

    @PostMapping
    @Transactional
    public ResponseEntity<ReservationDto> createReservation(
            @RequestParam Long personId,
            @RequestParam Long bookId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "reservation:create:" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(
                "create", String.valueOf(personId), String.valueOf(bookId), String.valueOf(expiryDate));
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return ResponseEntity.status(HttpStatus.CREATED).body(entityMapper.toDto(reservationService.get(parseId(record))));
        }
        IdempotencyRecord reservationKey = idempotencyService.reserve(scope, key, fingerprint);
        Reservation created = reservationService.createReservation(personId, bookId, expiryDate, authentication.getName());
        idempotencyService.complete(reservationKey, HttpStatus.CREATED.value(), String.valueOf(created.getId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(entityMapper.toDto(created));
    }

    @PutMapping("/{id}/fulfill")
    @Transactional
    public ResponseEntity<ReservationDto> fulfillReservation(@PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        return mutateReservation("fulfill", id, rawKey, authentication,
                () -> reservationService.fulfillReservation(id, authentication.getName()));
    }

    @PutMapping("/{id}/cancel")
    @Transactional
    public ResponseEntity<ReservationDto> cancelReservation(@PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        return mutateReservation("cancel", id, rawKey, authentication,
                () -> reservationService.cancelReservation(id, authentication.getName()));
    }

    private ResponseEntity<ReservationDto> mutateReservation(String action, Long id, String rawKey,
            Authentication authentication, java.util.function.Supplier<Reservation> mutation) {
        String key = requireKey(rawKey);
        String scope = "reservation:" + action + ":" + id + ":" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(action, String.valueOf(id));
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return ResponseEntity.ok(entityMapper.toDto(reservationService.get(parseId(record))));
        }
        IdempotencyRecord reservationKey = idempotencyService.reserve(scope, key, fingerprint);
        Reservation result = mutation.get();
        idempotencyService.complete(reservationKey, HttpStatus.OK.value(), String.valueOf(result.getId()));
        return ResponseEntity.ok(entityMapper.toDto(result));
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
                    "The previous reservation request cannot be safely replayed");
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

    @GetMapping("/active")
    public List<ReservationDto> listActive() {
        return reservationService.getActiveReservations().stream()
                .map(entityMapper::toDto)
                .toList();
    }
}
