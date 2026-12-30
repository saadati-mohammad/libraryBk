package ir.iau.library.controller;

import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.dto.BookLoanFilterDto;
import ir.iau.library.dto.CreateLoanRequestDto;
import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.service.BookLoanService;
import ir.iau.library.service.IdempotencyService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/loan")
public class BookLoanController {

    @Autowired
    private BookLoanService loanService;
    @Autowired
    private IdempotencyService idempotencyService;

    @GetMapping
    public Page<BookLoanDto> listLoans(BookLoanFilterDto filter,
            @PageableDefault(sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return loanService.findAllFiltered(filter, pageable);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<BookLoanDto> createLoan(@Valid @RequestBody CreateLoanRequestDto request,
            @RequestHeader(name = "Idempotency-Key") String idempotencyKey,
            Authentication authentication) {
        String key = requireKey(idempotencyKey);
        String scope = "loan:create:" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(
                "create", String.valueOf(request.getPersonId()), String.valueOf(request.getBookId()),
                String.valueOf(request.getBookItemId()), request.getBookItemBarcode(), request.getNotes());

        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return ResponseEntity.status(HttpStatus.CREATED).body(loanService.get(parseLoanId(record)));
        }

        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        BookLoanDto createdLoan = loanService.createLoan(request, authentication.getName());
        if (createdLoan.getId() == null) {
            throw new IllegalStateException("Created loan did not return an id");
        }
        idempotencyService.complete(reservation, HttpStatus.CREATED.value(), String.valueOf(createdLoan.getId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(createdLoan);
    }

    @PutMapping("/{id}/return")
    @Transactional
    public ResponseEntity<BookLoanDto> returnBook(@PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key") String idempotencyKey,
            Authentication authentication) {
        return idempotentLoanMutation("return", id, idempotencyKey, authentication,
                () -> loanService.returnBook(id, authentication.getName()));
    }

    @PutMapping("/{id}/renew")
    @Transactional
    public ResponseEntity<BookLoanDto> renewLoan(@PathVariable Long id,
            @RequestHeader(name = "Idempotency-Key") String idempotencyKey,
            Authentication authentication) {
        return idempotentLoanMutation("renew", id, idempotencyKey, authentication,
                () -> loanService.renewLoan(id, null, null, authentication.getName()));
    }

    private ResponseEntity<BookLoanDto> idempotentLoanMutation(String action, Long id, String rawKey,
            Authentication authentication, java.util.function.Supplier<BookLoanDto> mutation) {
        String key = requireKey(rawKey);
        String scope = "loan:" + action + ":" + id + ":" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(action, String.valueOf(id));
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return ResponseEntity.ok(loanService.get(parseLoanId(record)));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        BookLoanDto result = mutation.get();
        idempotencyService.complete(reservation, HttpStatus.OK.value(), String.valueOf(result.getId()));
        return ResponseEntity.ok(result);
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
        if (record.getRequestFingerprint() == null || !fingerprint.equals(record.getRequestFingerprint())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This idempotency key was already used with a different or legacy request");
        }
        if (record.getStatusCode() == null || record.getStatusCode() == 0
                || "PENDING".equals(record.getResponseBody())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The original request is still pending");
        }
    }

    private static Long parseLoanId(IdempotencyRecord record) {
        try {
            return Long.parseLong(record.getResponseBody());
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The stored idempotency response cannot be replayed", e);
        }
    }
}
