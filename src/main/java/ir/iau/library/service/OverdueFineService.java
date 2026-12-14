package ir.iau.library.service;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.entity.LoanStatus;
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
        int graceDays = safeInt("fines.graceDays", 0);
        int perDay = safeInt("fines.perDayAmount", 10000);
        int maxAmount = safeInt("fines.maxAmount", 500000);
        List<BookLoan> overdue = loanRepository.findByStatus(LoanStatus.OVERDUE);
        int count = 0;
        for (BookLoan loan : overdue) {
            if (loan.getDueDate() == null) continue;
            long days = ChronoUnit.DAYS.between(loan.getDueDate(), today) - graceDays;
            if (days <= 0) continue;
            long amount = Math.min((long) days * perDay, maxAmount);
            if (amount <= 0) continue;
            Fine existing = fineRepository.findAll().stream()
                    .filter(f -> f.getLoan() != null && f.getLoan().getId().equals(loan.getId())
                            && (f.getStatus() == FineStatus.OUTSTANDING || f.getStatus() == FineStatus.PARTIALLY_PAID))
                    .findFirst().orElse(null);
            boolean hasAnyFineForLoan = fineRepository.findAll().stream()
                    .anyMatch(f -> f.getLoan() != null && f.getLoan().getId().equals(loan.getId()));
            if (existing == null && !hasAnyFineForLoan) {
                Fine fine = Fine.builder()
                        .person(loan.getPerson())
                        .loan(loan)
                        .amount((int) amount)
                        .paidAmount(0)
                        .currency(appSettingService.getValueOrDefault("fines.currency", "IRR"))
                        .status(FineStatus.OUTSTANDING)
                        .reason("دیرکرد بازگشت کتاب: " + (loan.getBook() != null ? loan.getBook().getTitle() : ""))
                        .createdAt(java.time.Instant.now())
                        .build();
                fineRepository.save(fine);
                count++;
            } else if (existing.getAmount() == null || existing.getAmount() < amount) {
                existing.setAmount((int) amount);
                fineRepository.save(existing);
            }
        }
        return count;
    }

    private int safeInt(String key, int def) {
        try { return Integer.parseInt(appSettingService.getValueOrDefault(key, String.valueOf(def))); }
        catch (Exception e) { return def; }
    }
}
