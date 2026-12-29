package ir.iau.library.controller;

import ir.iau.library.dto.CreateFineRequest;
import ir.iau.library.dto.FineDto;
import ir.iau.library.dto.PayFineRequest;
import ir.iau.library.dto.PaymentDto;
import ir.iau.library.dto.WaiveFineRequest;
import ir.iau.library.service.FineService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fines")
@RequiredArgsConstructor
public class FineController {
    private final FineService service;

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
    public ResponseEntity<FineDto> create(@Valid @RequestBody CreateFineRequest request,
                                          Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(
                request.personId(), request.loanId(), request.amount(),
                request.reason(), request.note(), authentication.getName()));
    }

    @PostMapping("/{id}/pay")
    public FineDto pay(@PathVariable Long id,
                       @Valid @RequestBody(required = false) PayFineRequest request,
                       Authentication authentication) {
        PayFineRequest body = request == null ? new PayFineRequest(null, null, null, null) : request;
        return service.pay(id, authentication.getName(), body.amount(), body.method(),
                body.referenceCode(), body.note());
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
