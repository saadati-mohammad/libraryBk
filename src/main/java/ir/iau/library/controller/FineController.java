package ir.iau.library.controller;

import ir.iau.library.dto.CreateFineRequest;
import ir.iau.library.dto.FineDto;
import ir.iau.library.dto.PayFineRequest;
import ir.iau.library.dto.PaymentDto;
import ir.iau.library.dto.WaiveFineRequest;
import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.service.FineService;
import ir.iau.library.service.IdempotencyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
public class FineController {
    private final FineService service;
    private final IdempotencyService idempotencyService;

    @GetMapping
    public Page<FineDto> list(@RequestParam(required = false) String status,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size) {
        return service.list(status, page, size);
    }

    @GetMapping("/person/{personId}")
    public List<FineDto> listForPerson(@PathVariable Long personId) {
        return service.listForPerson(personId);
    }

    @PostMapping
    public org.springframework.http.ResponseEntity<FineDto> create(@Valid @RequestBody CreateFineRequest request,
                                                                   Authentication authentication) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.CREATED).body(service.create(
                request.personId(), request.loanId(), request.amount(),
                request.reason(), request.note(), authentication.getName()));
    }

    @PostMapping("/{id}/pay")
    @Transactional
    public FineDto pay(@PathVariable Long id,
                       @Valid @RequestBody(required = false) PayFineRequest request,
                       @RequestHeader("Idempotency-Key") String idempotencyKey,
                       Authentication authentication) {
        String key = idempotencyKey == null ? "" : idempotencyKey.trim();
        if (key.isBlank() || key.length() > 120) {
            throw new IllegalArgumentException("Idempotency-Key must contain 1 to 120 characters");
        }
        String actorScope = UUID.nameUUIDFromBytes(authentication.getName().getBytes(StandardCharsets.UTF_8)).toString();
        String scope = "fine:pay:" + id + ":" + actorScope;
        PayFineRequest body = request == null
                ? new PayFineRequest(null, null, null, null) : request;
        String fingerprint = idempotencyService.fingerprint(
                "pay", String.valueOf(id), String.valueOf(body.amount()),
                body.method(), body.referenceCode(), body.note());
        var existing = idempotencyService.find(scope, key);
        if (existing.isPresent()) {
            IdempotencyRecord record = existing.get();
            if (record.getRequestFingerprint() == null || !fingerprint.equals(record.getRequestFingerprint())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "This idempotency key was already used with a different or legacy payment request");
            }
            if (record.getStatusCode() == null || record.getStatusCode() == 0
                    || "PENDING".equals(record.getResponseBody())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "The original payment request is still pending; reconcile it before continuing");
            }
            return service.get(id);
        }

        IdempotencyRecord reservation = idempotencyService.reserve(scope, key, fingerprint);
        FineDto paid = service.pay(id, authentication.getName(), body.amount(), body.method(),
                body.referenceCode(), body.note());
        idempotencyService.complete(reservation, HttpStatus.OK.value(), String.valueOf(id));
        return paid;
    }

    @PostMapping("/{id}/waive")
    public FineDto waive(@PathVariable Long id, @Valid @RequestBody WaiveFineRequest request,
                         Authentication authentication) {
        return service.waive(id, request.reason(), authentication.getName());
    }

    @GetMapping("/{id}/payments")
    public List<PaymentDto> payments(@PathVariable Long id) {
        return service.paymentsForFine(id);
    }
}
