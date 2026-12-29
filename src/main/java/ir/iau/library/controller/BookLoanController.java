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
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {
        String scope = "loan:create";
        String key = idempotencyKey == null ? "" : idempotencyKey.trim();
        if (key.length() > 120) {
            throw new IllegalArgumentException("Idempotency-Key must be at most 120 characters");
        }

        IdempotencyRecord reservation = null;
        if (!key.isBlank()) {
            if (idempotencyService.find(scope, key).isPresent()) {
                return ResponseEntity.status(HttpStatus.CONFLICT).build();
            }
            // saveAndFlush hits the unique database constraint before creating the loan.
            // A concurrent duplicate fails here, so it cannot create a second loan.
            reservation = idempotencyService.reserve(scope, key);
        }

        BookLoanDto createdLoan = loanService.createLoan(request, authentication.getName());
        if (reservation != null && createdLoan.getId() != null) {
            idempotencyService.complete(reservation, HttpStatus.CREATED.value(), String.valueOf(createdLoan.getId()));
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
