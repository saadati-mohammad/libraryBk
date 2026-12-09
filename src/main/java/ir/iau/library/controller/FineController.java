package ir.iau.library.controller;

import ir.iau.library.dto.FineDto;
import ir.iau.library.dto.PaymentDto;
import ir.iau.library.service.FineService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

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
    public ResponseEntity<FineDto> create(@RequestBody Map<String, Object> body) {
        Long personId = body.get("personId") == null ? null : ((Number) body.get("personId")).longValue();
        Long loanId = body.get("loanId") == null ? null : ((Number) body.get("loanId")).longValue();
        Integer amount = body.get("amount") == null ? null : ((Number) body.get("amount")).intValue();
        String reason = body.get("reason") == null ? null : String.valueOf(body.get("reason"));
        String note = body.get("note") == null ? null : String.valueOf(body.get("note"));
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(personId, loanId, amount, reason, note));
    }

    @PostMapping("/{id}/pay")
    public FineDto pay(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body, Authentication auth) {
        Map<String, Object> b = body == null ? Map.of() : body;
        Integer amount = b.get("amount") == null ? null : ((Number) b.get("amount")).intValue();
        String method = b.get("method") == null ? null : String.valueOf(b.get("method"));
        String referenceCode = b.get("referenceCode") == null ? null : String.valueOf(b.get("referenceCode"));
        String note = b.get("note") == null ? null : String.valueOf(b.get("note"));
        String actor = auth != null ? auth.getName() : null;
        return service.pay(id, actor, amount, method, referenceCode, note);
    }

    @PostMapping("/{id}/waive")
    public FineDto waive(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null || body.get("reason") == null ? null : String.valueOf(body.get("reason"));
        return service.waive(id, reason);
    }

    @GetMapping("/{id}/payments")
    public List<PaymentDto> payments(@PathVariable Long id) {
        return service.paymentsForFine(id);
    }
}
