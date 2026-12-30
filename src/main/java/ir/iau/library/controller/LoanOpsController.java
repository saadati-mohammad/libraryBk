package ir.iau.library.controller;

import ir.iau.library.dto.ChangeLoanDueDateRequest;
import ir.iau.library.dto.ChangeLoanStatusRequest;
import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.service.AuditEventService;
import ir.iau.library.service.BookLoanService;
import ir.iau.library.service.IdempotencyService;
import ir.iau.library.entity.IdempotencyRecord;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/loan")
@RequiredArgsConstructor
public class LoanOpsController {
    private final BookLoanRepository loanRepository;
    private final BookLoanService loanService;
    private final AuditEventService auditEventService;
    private final IdempotencyService idempotencyService;

    @PostMapping("/{id}/due-date")
    @Transactional
    public Map<String, Object> changeDueDate(@PathVariable Long id,
            @Valid @RequestBody ChangeLoanDueDateRequest request,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "loan:due-date:" + id + ":" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(
                "due-date", String.valueOf(id), String.valueOf(request.dueDate()), request.reason());
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            BookLoanDto current = loanService.get(parseLoanId(record));
            return Map.of("id", id, "dueDate", current.getDueDate().toString(),
                    "status", current.getStatus());
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        BookLoan loan = loanRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (loan.getStatus() != LoanStatus.ON_LOAN && loan.getStatus() != LoanStatus.OVERDUE) {
            throw new IllegalStateException("Only active or overdue loans can have their due date changed");
        }

        LocalDate oldDueDate = loan.getDueDate();
        LocalDate newDueDate = request.dueDate();
        loan.setDueDate(newDueDate);
        loan.setStatus(newDueDate.isBefore(LocalDate.now()) ? LoanStatus.OVERDUE : LoanStatus.ON_LOAN);
        loanRepository.save(loan);

        auditEventService.record(authentication.getName(), "LOAN_DUE_DATE_CHANGED", "BookLoan",
                String.valueOf(id), Map.of("oldDueDate", oldDueDate.toString(),
                        "newDueDate", newDueDate.toString(), "reason", request.reason().trim()));
        idempotencyService.complete(reservation, HttpStatus.OK.value(), String.valueOf(id));
        return Map.of("id", id, "dueDate", newDueDate.toString(), "status", loan.getStatus().name());
    }

    @PostMapping("/{id}/status")
    @Transactional
    public BookLoanDto changeStatus(@PathVariable Long id,
            @Valid @RequestBody ChangeLoanStatusRequest request,
            @RequestHeader(name = "Idempotency-Key") String rawKey,
            Authentication authentication) {
        String key = requireKey(rawKey);
        String scope = "loan:status:" + id + ":" + actorScope(authentication);
        String fingerprint = idempotencyService.fingerprint(
                "status", String.valueOf(id), String.valueOf(request.status()), request.reason());
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            assertReplayMatches(record, fingerprint);
            return loanService.get(parseLoanId(record));
        }
        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        BookLoanDto result;
        if (request.status() == LoanStatus.RETURNED) {
            result = loanService.returnBook(id, authentication.getName(), request.reason());
        } else {
            result = loanService.updateOperationalStatus(id, request.status(),
                    authentication.getName(), request.reason());
        }
        idempotencyService.complete(reservation, HttpStatus.OK.value(), String.valueOf(result.getId()));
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
                    "The previous loan operation cannot be safely replayed");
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
