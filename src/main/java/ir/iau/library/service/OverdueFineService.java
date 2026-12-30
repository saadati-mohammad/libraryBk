package ir.iau.library.service;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.entity.MembershipPlan;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.FineRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OverdueFineService {
    private final BookLoanRepository loanRepository;
    private final FineRepository fineRepository;
    private final AppSettingService appSettingService;
    private final FineLedgerService fineLedgerService;
    private final java.util.concurrent.atomic.AtomicBoolean running = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final Clock clock = Clock.systemDefaultZone();

    @Scheduled(cron = "${app.fine.accrual-cron:0 45 2 * * *}")
    public void scheduledAccrual() {
        if (!running.compareAndSet(false, true)) return;
        try {
            int created = accrueOverdueFines();
            if (created > 0) log.info("Accrued {} overdue fine(s)", created);
        } catch (Exception e) {
            log.error("Overdue fine accrual failed: {}", e.getMessage(), e);
        } finally {
            running.set(false);
        }
    }

    @Transactional
    public int accrueOverdueFines() {
        LocalDate today = LocalDate.now(clock);
        int graceDays = Math.max(0, safeInt("fines.graceDays", 0));
        int defaultPerDay = Math.max(0, safeInt("fines.perDayAmount", 10000));
        int maxAmount = Math.max(0, safeInt("fines.maxAmount", 500000));
        List<BookLoan> overdue = loanRepository.findByStatus(LoanStatus.OVERDUE);
        int count = 0;
        for (BookLoan candidate : overdue) {
            BookLoan loan = loanRepository.findByIdForUpdate(candidate.getId()).orElse(null);
            if (loan == null || loan.getStatus() != LoanStatus.OVERDUE || loan.getDueDate() == null) continue;
            int perDay = resolveFinePerDay(loan.getPerson(), defaultPerDay);
            if (perDay <= 0) continue;
            long days = ChronoUnit.DAYS.between(loan.getDueDate(), today) - graceDays;
            if (days <= 0) continue;
            long amount = Math.min((long) days * perDay, maxAmount);
            if (amount <= 0) continue;
            List<Fine> priorFines = fineRepository.findByLoanIdOrderByCreatedAtDesc(loan.getId());
            Fine existing = priorFines.stream()
                    .filter(f -> f.getStatus() == FineStatus.OUTSTANDING || f.getStatus() == FineStatus.PARTIALLY_PAID)
                    .findFirst().orElse(null);
            long previouslyAssessed = priorFines.stream()
                    .mapToLong(f -> f.getAmount() == null ? 0L : Math.max(0L, f.getAmount().longValue()))
                    .sum();

            if (existing != null) {
                // A fine can have earlier paid/waived entries for the same still-overdue
                // loan. Grow only the active entry by the incremental cumulative charge;
                // never rewrite a payment or a historical ledger row.
                long otherAssessed = previouslyAssessed
                        - Math.max(0L, existing.getAmount() == null ? 0L : existing.getAmount().longValue());
                long targetForActiveFine = amount - otherAssessed;
                int previousAmount = existing.getAmount() == null ? 0 : existing.getAmount();
                if (targetForActiveFine > previousAmount) {
                    int updatedAmount = Math.toIntExact(targetForActiveFine);
                    int delta = updatedAmount - previousAmount;
                    existing.setAmount(updatedAmount);
                    int paid = existing.getPaidAmount() == null ? 0 : existing.getPaidAmount();
                    existing.setStatus(paid > 0 ? FineStatus.PARTIALLY_PAID : FineStatus.OUTSTANDING);
                    existing.setPaidAt(null);
                    Fine saved = fineRepository.save(existing);
                    fineLedgerService.append(saved, "CHARGE", delta,
                            Math.max(0, updatedAmount - paid),
                            "Additional automatic overdue accrual", "SYSTEM", null);
                    count++;
                }
            } else if (amount > previouslyAssessed) {
                // If a previous fine was fully paid or waived while the book remains
                // overdue, create a new fine only for the new days' increment. This keeps
                // old paid/waived records immutable and lets accrual resume after them.
                int incrementalAmount = Math.toIntExact(amount - previouslyAssessed);
                Fine fine = Fine.builder()
                        .person(loan.getPerson())
                        .loan(loan)
                        .amount(incrementalAmount)
                        .paidAmount(0)
                        .currency(appSettingService.getValueOrDefault("fines.currency", "IRR"))
                        .status(FineStatus.OUTSTANDING)
                        .reason(truncate("دیرکرد بازگشت کتاب: " + (loan.getBook() != null ? loan.getBook().getTitle() : ""), 255))
                        .createdAt(java.time.Instant.now())
                        .build();
                Fine saved = fineRepository.save(fine);
                fineLedgerService.append(saved, "CHARGE", incrementalAmount, incrementalAmount,
                        "Automatic overdue accrual", "SYSTEM", null);
                count++;
            }
        }
        return count;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private int resolveFinePerDay(Person person, int defaultPerDay) {
        MembershipPlan plan = person == null ? null : person.getMembershipPlan();
        if (plan != null && Boolean.TRUE.equals(plan.getActive())) {
            return Math.max(0, plan.getFinePerDay() == null ? 0 : plan.getFinePerDay());
        }
        return defaultPerDay;
    }

    private int safeInt(String key, int def) {
        try { return Integer.parseInt(appSettingService.getValueOrDefault(key, String.valueOf(def))); }
        catch (Exception e) { return def; }
    }
}
