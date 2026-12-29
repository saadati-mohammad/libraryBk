package ir.iau.library.controller;

import ir.iau.library.dto.ChangeLoanDueDateRequest;
import ir.iau.library.dto.ChangeLoanStatusRequest;
import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.service.AuditEventService;
import ir.iau.library.service.BookLoanService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/loan")
@RequiredArgsConstructor
public class LoanOpsController {
    private final BookLoanRepository loanRepository;
    private final BookLoanService loanService;
    private final AuditEventService auditEventService;

    @PostMapping("/{id}/due-date")
    @Transactional
    public Map<String, Object> changeDueDate(@PathVariable Long id,
                                             @Valid @RequestBody ChangeLoanDueDateRequest request,
                                             Authentication authentication) {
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
        return Map.of("id", id, "dueDate", newDueDate.toString(), "status", loan.getStatus().name());
    }

    @PostMapping("/{id}/status")
    public BookLoanDto changeStatus(@PathVariable Long id,
                                    @Valid @RequestBody ChangeLoanStatusRequest request,
                                    Authentication authentication) {
        if (request.status() != LoanStatus.RETURNED) {
            throw new IllegalArgumentException(
                    "Direct status changes are disabled; use the supported return workflow or inventory workflow");
        }
        return loanService.returnBook(id, authentication.getName(), request.reason());
    }
}
