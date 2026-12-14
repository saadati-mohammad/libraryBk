package ir.iau.library.controller;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.service.AuditEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/loan")
@RequiredArgsConstructor
public class LoanOpsController {
    private final BookLoanRepository loanRepository;
    private final AuditEventService auditEventService;

    @PostMapping("/{id}/due-date")
    public Map<String, Object> changeDueDate(@PathVariable Long id, @RequestBody Map<String, String> body) {
        BookLoan loan = loanRepository.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Loan not found"));
        LocalDate newDue = LocalDate.parse(body.get("dueDate"));
        LocalDate old = loan.getDueDate();
        loan.setDueDate(newDue);
        loanRepository.save(loan);
        auditEventService.recordSafe(null, "LOAN_DUE_DATE_CHANGED", "BookLoan", String.valueOf(id), Map.of("oldDueDate", String.valueOf(old), "newDueDate", String.valueOf(newDue), "reason", body.getOrDefault("reason","")));
        return Map.of("id", id, "dueDate", newDue.toString());
    }

    @PostMapping("/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        BookLoan loan = loanRepository.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Loan not found"));
        LoanStatus newStatus = LoanStatus.valueOf(body.get("status"));
        LoanStatus old = loan.getStatus();
        loan.setStatus(newStatus);
        if (newStatus == LoanStatus.RETURNED && loan.getReturnDate() == null) loan.setReturnDate(LocalDate.now());
        loanRepository.save(loan);
        auditEventService.recordSafe(null, "LOAN_STATUS_CHANGED", "BookLoan", String.valueOf(id), Map.of("oldStatus", String.valueOf(old), "newStatus", String.valueOf(newStatus), "reason", body.getOrDefault("reason","")));
        return Map.of("id", id, "status", newStatus.name());
    }
}
