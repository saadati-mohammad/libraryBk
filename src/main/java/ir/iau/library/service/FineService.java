package ir.iau.library.service;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.entity.Payment;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.FineRepository;
import ir.iau.library.repository.PaymentRepository;
import ir.iau.library.repository.PersonRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FineService {
    private final FineRepository fines;
    private final PaymentRepository payments;
    private final PersonRepository people;
    private final BookLoanRepository loans;

    @Transactional(readOnly = true)
    public Page<Fine> list(String status, int page, int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        if (status == null || status.isBlank()) return fines.findAllByOrderByCreatedAtDesc(pageable);
        return fines.findByStatus(FineStatus.valueOf(status.trim().toUpperCase()), pageable);
    }

    @Transactional(readOnly = true)
    public List<Fine> listForPerson(Long personId) { return fines.findByPersonIdOrderByCreatedAtDesc(personId); }

    @Transactional
    public Fine create(Long personId, Long loanId, Integer amount, String reason, String note) {
        Person person = people.findById(personId).orElseThrow(() -> new EntityNotFoundException("Person not found"));
        BookLoan loan = null;
        if (loanId != null) loan = loans.findById(loanId).orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (amount == null || amount < 0) throw new IllegalArgumentException("amount must be >= 0");
        Fine fine = Fine.builder()
                .person(person)
                .loan(loan)
                .amount(amount)
                .currency("IRR")
                .reason(reason == null || reason.isBlank() ? "OVERDUE" : reason.trim())
                .status(FineStatus.OUTSTANDING)
                .createdAt(Instant.now())
                .note(note)
                .build();
        return fines.save(fine);
    }

    @Transactional
    public Fine pay(Long fineId, String actor, Integer amount, String method, String referenceCode, String note) {
        Fine fine = fines.findById(fineId).orElseThrow(() -> new EntityNotFoundException("Fine not found"));
        if (fine.getStatus() != FineStatus.OUTSTANDING) throw new IllegalStateException("Only outstanding fines can be paid");
        int paidAmount = amount == null ? fine.getAmount() : amount;
        if (paidAmount <= 0) throw new IllegalArgumentException("amount must be > 0");
        payments.save(Payment.builder()
                .person(fine.getPerson())
                .fine(fine)
                .amount(paidAmount)
                .currency(fine.getCurrency() == null ? "IRR" : fine.getCurrency())
                .method(method == null || method.isBlank() ? "CASH" : method.trim().toUpperCase())
                .referenceCode(referenceCode)
                .note(note)
                .createdAt(Instant.now())
                .createdBy(actor)
                .build());
        fine.setStatus(FineStatus.PAID);
        fine.setPaidAt(Instant.now());
        return fines.save(fine);
    }

    @Transactional
    public Fine waive(Long fineId, String reason) {
        Fine fine = fines.findById(fineId).orElseThrow(() -> new EntityNotFoundException("Fine not found"));
        if (fine.getStatus() != FineStatus.OUTSTANDING) throw new IllegalStateException("Only outstanding fines can be waived");
        fine.setStatus(FineStatus.WAIVED);
        fine.setWaivedAt(Instant.now());
        fine.setWaivedReason(reason);
        return fines.save(fine);
    }

    @Transactional(readOnly = true)
    public List<Payment> paymentsForFine(Long fineId) { return payments.findByFineIdOrderByCreatedAtDesc(fineId); }
}
