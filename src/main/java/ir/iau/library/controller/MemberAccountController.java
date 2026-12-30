package ir.iau.library.controller;

import ir.iau.library.dto.CreateMemberReservationDto;
import ir.iau.library.dto.MemberLoanDto;
import ir.iau.library.dto.FineDto;
import ir.iau.library.dto.MemberProfileDto;
import ir.iau.library.dto.MemberReservationDto;
import ir.iau.library.dto.UpdateMemberProfileDto;
import ir.iau.library.service.MemberAccountService;
import ir.iau.library.service.IdempotencyService;
import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.security.AccessControl;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequestMapping("/api/account")
@RequiredArgsConstructor
public class MemberAccountController {
    private final MemberAccountService accountService;
    private final IdempotencyService idempotencyService;

    @GetMapping("/me")
    public MemberProfileDto profile(Principal principal) {
        return accountService.profile(AccessControl.requireUsername(principal));
    }

    @PatchMapping("/profile")
    public MemberProfileDto updateProfile(Principal principal,
                                          @Valid @RequestBody UpdateMemberProfileDto update) {
        return accountService.updateProfile(AccessControl.requireUsername(principal), update);
    }

    @GetMapping("/loans")
    public Page<MemberLoanDto> loans(Principal principal,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int size) {
        return accountService.loans(AccessControl.requireUsername(principal), page, size);
    }

    @GetMapping("/fines")
    public List<FineDto> fines(Principal principal) {
        return accountService.fines(AccessControl.requireUsername(principal));
    }

    @GetMapping("/reservations")
    public List<MemberReservationDto> reservations(Principal principal) {
        return accountService.reservations(AccessControl.requireUsername(principal));
    }

    @PostMapping("/reservations")
    public ResponseEntity<MemberReservationDto> reserve(Principal principal,
            @Valid @RequestBody CreateMemberReservationDto request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.reserve(AccessControl.requireUsername(principal), request.bookId()));
    }

    @DeleteMapping("/reservations/{id}")
    public ResponseEntity<Void> cancelReservation(Principal principal, @PathVariable Long id) {
        accountService.cancelReservation(AccessControl.requireUsername(principal), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/loans/{id}/renew")
    @Transactional
    public MemberLoanDto renewLoan(Principal principal, @PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key") String rawKey) {
        String username = AccessControl.requireUsername(principal);
        String key = rawKey == null ? "" : rawKey.trim();
        if (key.isBlank() || key.length() > 120) {
            throw new IllegalArgumentException("Idempotency-Key must contain 1 to 120 characters");
        }
        String actorScope = UUID.nameUUIDFromBytes(username.getBytes(StandardCharsets.UTF_8)).toString();
        String scope = "member:loan:renew:" + id + ":" + actorScope;
        String fingerprint = idempotencyService.fingerprint("member-renew", username, String.valueOf(id));
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            if (record.getRequestFingerprint() == null
                    || !fingerprint.equals(record.getRequestFingerprint())
                    || record.getStatusCode() == null || record.getStatusCode() == 0
                    || "PENDING".equals(record.getResponseBody())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "The previous renewal request cannot be safely replayed");
            }
            return accountService.loan(username, id);
        }

        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        MemberLoanDto renewed = accountService.renewLoan(username, id);
        idempotencyService.complete(reservation, HttpStatus.OK.value(), String.valueOf(id));
        return renewed;
    }
}
