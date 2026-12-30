package ir.iau.library.controller;

import ir.iau.library.dto.ReservationDto;
import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.entity.Reservation;
import ir.iau.library.service.EntityMapper;
import ir.iau.library.service.IdempotencyService;
import ir.iau.library.service.ReservationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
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
import java.time.LocalDate;
import java.util.UUID;
import java.util.function.Supplier;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationOpsController {
    private final ReservationService reservationService;
    private final EntityMapper entityMapper;
    private final IdempotencyService idempotencyService;

    @PostMapping("/{id}/suspend")
    @Transactional
    public ReservationDto suspend(@PathVariable Long id,
            @Valid @RequestBody SuspendRequest request,
            @RequestHeader(name = "Idempotency-Key") String key,
            Authentication authentication) {
        String fingerprint = idempotencyService.fingerprint("suspend", String.valueOf(id), request.until().toString());
        return mutate("suspend", id, key, fingerprint, authentication,
                () -> reservationService.suspendReservation(id, request.until(), authentication.getName()));
    }

    @PostMapping("/{id}/resume")
    @Transactional
    public ReservationDto resume(@PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key") String key,
            Authentication authentication) {
        String fingerprint = idempotencyService.fingerprint("resume", String.valueOf(id));
        return mutate("resume", id, key, fingerprint, authentication,
                () -> reservationService.resumeReservation(id, authentication.getName()));
    }

    @PostMapping("/{id}/pickup-location")
    @Transactional
    public ReservationDto pickupLocation(@PathVariable Long id,
            @Valid @RequestBody PickupDetailsRequest request,
            @RequestHeader(name = "Idempotency-Key") String key,
            Authentication authentication) {
        String location = request.pickupLocation().trim();
        String fingerprint = idempotencyService.fingerprint("pickup", String.valueOf(id),
                location, String.valueOf(request.pickupExpiryDate()));
        return mutate("pickup", id, key, fingerprint, authentication,
                () -> reservationService.updatePickupDetails(id, location,
                        request.pickupExpiryDate(), authentication.getName()));
    }

    private ReservationDto mutate(String action, Long id, String rawKey, String fingerprint,
                                  Authentication authentication, Supplier<Reservation> mutation) {
        String key = requireKey(rawKey);
        String scope = "reservation:ops:" + action + ":" + id + ":" + actorScope(authentication);
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return entityMapper.toDto(reservationService.get(parseId(record)));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        Reservation updated = mutation.get();
        idempotencyService.complete(reservation, HttpStatus.OK.value(), String.valueOf(updated.getId()));
        return entityMapper.toDto(updated);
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
                    "The previous reservation operation cannot be safely replayed");
        }
    }

    private static Long parseId(IdempotencyRecord record) {
        try {
            return Long.parseLong(record.getResponseBody());
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The stored reservation response cannot be replayed", e);
        }
    }

    public record SuspendRequest(@NotNull @Future LocalDate until) {}

    public record PickupDetailsRequest(
            @NotBlank @Size(max = 200) String pickupLocation,
            LocalDate pickupExpiryDate) {}
}
