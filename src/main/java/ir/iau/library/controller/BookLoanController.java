package ir.iau.library.controller;

import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.dto.BookLoanFilterDto;
import ir.iau.library.dto.CreateLoanRequestDto;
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
    public ResponseEntity<BookLoanDto> createLoan(@Valid @RequestBody CreateLoanRequestDto request,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {
        String scope = "loan:create";
        String key = idempotencyKey == null ? "" : idempotencyKey.trim();
        if (!key.isBlank() && idempotencyService.find(scope, key).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        BookLoanDto createdLoan = loanService.createLoan(request, authentication.getName());
        if (!key.isBlank() && createdLoan.getId() != null) {
            try {
                idempotencyService.save(scope, key, 201, String.valueOf(createdLoan.getId()));
            } catch (Exception ignored) {
                // A concurrent request may win the unique-key race; replay is never silently duplicated.
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(createdLoan);
    }

    @PutMapping("/{id}/return")
    public ResponseEntity<BookLoanDto> returnBook(@PathVariable Long id, Authentication authentication) {
        BookLoanDto updatedLoan = loanService.returnBook(id, authentication.getName());
        return ResponseEntity.ok(updatedLoan);
    }

    @PutMapping("/{id}/renew")
    public ResponseEntity<BookLoanDto> renewLoan(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(loanService.renewLoan(id, null, null, authentication.getName()));
    }
}
