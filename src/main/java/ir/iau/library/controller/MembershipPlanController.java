package ir.iau.library.controller;

import ir.iau.library.dto.BulkMembershipAssignmentRequest;
import ir.iau.library.dto.MembershipPlanDto;
import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.service.IdempotencyService;
import ir.iau.library.service.MembershipPlanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/membership-plans")
@RequiredArgsConstructor
public class MembershipPlanController {
    private final MembershipPlanService service;
    private final IdempotencyService idempotencyService;

    @GetMapping
    public List<MembershipPlanDto> list() {
        return service.list().stream().map(MembershipPlanDto::from).toList();
    }

    @GetMapping("/{id}")
    public MembershipPlanDto get(@PathVariable Long id) {
        return MembershipPlanDto.from(service.get(id));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<MembershipPlanDto> create(@Valid @RequestBody MembershipPlanDto dto,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "membership:create:" + actorScope(authentication);
        String fingerprint = planFingerprint(dto);
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(MembershipPlanDto.from(service.get(parseId(record))));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        MembershipPlanDto created = MembershipPlanDto.from(service.create(dto.toEntity(), authentication.getName()));
        idempotencyService.complete(reservation, HttpStatus.CREATED.value(), String.valueOf(created.id()));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "membership:delete:" + id + ":" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint("delete", String.valueOf(id));
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            assertReplayMatches(existing.get(), fingerprint);
            return ResponseEntity.noContent().build();
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        service.delete(id, authentication.getName());
        idempotencyService.complete(reservation, HttpStatus.NO_CONTENT.value(), String.valueOf(id));
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/assignments")
    @Transactional
    public MembershipPlanService.AssignmentResult assignMembers(
            @Valid @RequestBody BulkMembershipAssignmentRequest request,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        List<Long> ids = request.personIds().stream().sorted().toList();
        String scope = "membership:assign:" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(
                "assign", String.valueOf(request.planId()), ids.toString());
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            try {
                String[] values = record.getResponseBody().split("\\|", 3);
                Long planId = "null".equals(values[0]) ? null : Long.parseLong(values[0]);
                return new MembershipPlanService.AssignmentResult(
                        planId, Integer.parseInt(values[1]), Integer.parseInt(values[2]));
            } catch (RuntimeException e) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "The stored membership assignment response cannot be replayed", e);
            }
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        MembershipPlanService.AssignmentResult result =
                service.assignMembers(request.planId(), request.personIds(), authentication.getName());
        String response = String.valueOf(result.planId()) + "|"
                + result.requestedCount() + "|" + result.updatedCount();
        idempotencyService.complete(reservation, HttpStatus.OK.value(), response);
        return result;
    }

    @PutMapping("/{id}")
    @Transactional
    public MembershipPlanDto update(@PathVariable Long id, @Valid @RequestBody MembershipPlanDto dto,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "membership:update:" + id + ":" + actorScope(authentication);
        String fingerprint = planFingerprint(dto);
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return MembershipPlanDto.from(service.get(id));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        MembershipPlanDto updated = MembershipPlanDto.from(
                service.update(id, dto.toEntity(), authentication.getName()));
        idempotencyService.complete(reservation, HttpStatus.OK.value(), String.valueOf(id));
        return updated;
    }

    private String planFingerprint(MembershipPlanDto dto) {
        return idempotencyService.fingerprint(
                dto.code(), dto.name(), dto.description(),
                String.valueOf(dto.loanDays()), String.valueOf(dto.maxLoans()),
                String.valueOf(dto.maxRenewals()), String.valueOf(dto.maxReservations()),
                String.valueOf(dto.finePerDay()), String.valueOf(dto.active()));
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
                    "The previous membership plan request cannot be safely replayed");
        }
    }

    private static Long parseId(IdempotencyRecord record) {
        try {
            return Long.parseLong(record.getResponseBody());
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The stored membership plan response cannot be replayed", e);
        }
    }
}
