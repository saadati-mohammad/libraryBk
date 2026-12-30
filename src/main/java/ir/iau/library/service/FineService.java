package ir.iau.library.service;

import ir.iau.library.dto.FineDto;
import ir.iau.library.dto.PaymentDto;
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
    private final FineLedgerService fineLedgerService;

    @Transactional(readOnly = true)
    public Page<FineDto> list(String status, int page, int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<Fine> result = (status == null || status.isBlank())
                ? fines.findAllByOrderByCreatedAtDesc(pageable)
                : fines.findByStatus(FineStatus.valueOf(status.trim().toUpperCase()), pageable);
        return result.map(FineDto::from);
    }

    @Transactional(readOnly = true)
    public FineDto get(Long fineId) {
        Fine fine = fines.findById(fineId)
                .orElseThrow(() -> new EntityNotFoundException("Fine not found"));
        return FineDto.from(fine);
    }

    @Transactional(readOnly = true)
    public List<FineDto> listForPerson(Long personId) {
        return fines.findByPersonIdOrderByCreatedAtDesc(personId).stream().map(FineDto::from).toList();
    }

    @Transactional
    public FineDto create(Long personId, Long loanId, Integer amount, String reason, String note, String actor) {
        if (personId == null) {
            throw new IllegalArgumentException("personId is required");
        }
        Person person = people.findById(personId)
                .orElseThrow(() -> new EntityNotFoundException("Person not found"));
        BookLoan loan = null;
        if (loanId != null) {
            loan = loans.findById(loanId).orElseThrow(() -> new EntityNotFoundException("Loan not found"));
            if (loan.getPerson() == null || !personId.equals(loan.getPerson().getId())) {
                throw new IllegalArgumentException("The selected loan does not belong to the selected person");
            }
        }
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("amount must be > 0");
        }

        Fine fine = Fine.builder()
                .person(person)
                .loan(loan)
                .amount(amount)
                .paidAmount(0)
                .currency("IRR")
                .reason(reason == null || reason.isBlank() ? "OVERDUE" : reason.trim())
                .status(FineStatus.OUTSTANDING)
                .createdAt(Instant.now())
                .note(note)
                .build();
        Fine saved = fines.save(fine);
        fineLedgerService.append(saved, "CHARGE", amount, amount,
                note == null ? "Fine created" : note, actor, null);
        return FineDto.from(saved);
    }

    @Transactional
    public FineDto pay(Long fineId, String actor, Integer amount, String method, String referenceCode, String note) {
        Fine fine = fines.findByIdForUpdate(fineId)
                .orElseThrow(() -> new EntityNotFoundException("Fine not found"));
        if (fine.getStatus() != FineStatus.OUTSTANDING && fine.getStatus() != FineStatus.PARTIALLY_PAID) {
            throw new IllegalStateException("Only outstanding or partially paid fines can be paid");
        }

        int total = fine.getAmount() == null ? 0 : fine.getAmount();
        int alreadyPaid = fine.getPaidAmount() == null ? 0 : fine.getPaidAmount();
        int outstanding = Math.max(0, total - alreadyPaid);
        if (outstanding <= 0) {
            throw new IllegalStateException("Fine has no collectible balance");
        }
        int paymentAmount = amount == null ? outstanding : amount;
        if (paymentAmount <= 0) {
            throw new IllegalArgumentException("amount must be > 0");
        }
        if (paymentAmount > outstanding) {
            throw new IllegalArgumentException("Payment amount exceeds outstanding balance (" + outstanding + ")");
        }

        Payment payment = payments.save(Payment.builder()
                .person(fine.getPerson())
                .fine(fine)
                .amount(paymentAmount)
                .currency(fine.getCurrency() == null ? "IRR" : fine.getCurrency())
                .method(method == null || method.isBlank() ? "CASH" : method.trim().toUpperCase())
                .referenceCode(referenceCode)
                .note(note)
                .createdAt(Instant.now())
                .createdBy(actor)
                .build());

        int newPaid = alreadyPaid + paymentAmount;
        fine.setPaidAmount(newPaid);
        if (newPaid >= total) {
            fine.setStatus(FineStatus.PAID);
            fine.setPaidAt(Instant.now());
        } else {
            fine.setStatus(FineStatus.PARTIALLY_PAID);
            fine.setPaidAt(null);
        }
        Fine saved = fines.save(fine);
        fineLedgerService.appendPayment(saved, payment, -paymentAmount,
                Math.max(0, total - newPaid), note, actor);
        return FineDto.from(saved);
    }

    @Transactional
    public FineDto waive(Long fineId, String reason, String actor) {
        Fine fine = fines.findByIdForUpdate(fineId)
                .orElseThrow(() -> new EntityNotFoundException("Fine not found"));
        if (fine.getStatus() != FineStatus.OUTSTANDING && fine.getStatus() != FineStatus.PARTIALLY_PAID) {
            throw new IllegalStateException("Only outstanding or partially paid fines can be waived");
        }
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("A waiver reason of at most 500 characters is required");
        }

        int waivedAmount = fine.outstandingAmount();
        fine.setStatus(FineStatus.WAIVED);
        fine.setWaivedAt(Instant.now());
        fine.setWaivedReason(reason.trim());
        Fine saved = fines.save(fine);
        fineLedgerService.append(saved, "WAIVER", -waivedAmount, 0,
                reason.trim(), actor, null);
        return FineDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentDto> paymentsForFine(Long fineId) {
        return payments.findByFineIdOrderByCreatedAtDesc(fineId).stream().map(PaymentDto::from).toList();
    }
}
