package ir.iau.library.service;

import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.dto.BookLoanFilterDto;
import ir.iau.library.dto.CreateLoanRequestDto;
import ir.iau.library.entity.*;
import ir.iau.library.repository.*;
import ir.iau.library.specification.BookLoanSpecification;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
@Slf4j
public class BookLoanService {

    @Autowired private BookLoanRepository loanRepository;
    @Autowired private PersonRepository personRepository;
    @Autowired private BookRepository bookRepository;
    @Autowired private BookItemRepository bookItemRepository;
    @Autowired private FineRepository fineRepository;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private MembershipPlanRepository membershipPlanRepository;
    @Autowired private AppSettingService appSettingService;
    @Autowired private AuditEventService auditEventService;
    @Autowired private NotificationService notificationService;
    @Autowired(required = false) private HolidayService holidayService;
    @Autowired private Clock clock = Clock.systemDefaultZone();

    private static final int DEFAULT_LOAN_DURATION_DAYS = 14;
    private static final int DEFAULT_MAX_RENEWALS = 2;
    private static final int DEFAULT_MAX_ACTIVE_LOANS = 5;

    public BookLoanDto get(Long loanId) {
        BookLoan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        return convertToDto(loan);
    }

    public BookLoanDto createLoan(CreateLoanRequestDto request) {
        return createLoan(request, null);
    }

    public BookLoanDto createLoan(CreateLoanRequestDto request, String actor) {
        // Lock the book row first (current read) before any plain SELECT establishes a
        // REPEATABLE-READ snapshot — otherwise the active-loan COUNT can miss a concurrent
        // commit (MySQL InnoDB) and exceed copyCount.
        // Global lock order for member circulation is Person -> Book -> BookItem.
        // This serializes the member loan cap while the book lock serializes copy capacity.
        Person person = personRepository.findByIdForUpdate(request.getPersonId())
                .orElseThrow(() -> new EntityNotFoundException("Person not found"));
        Book book = bookRepository.findByIdForUpdate(request.getBookId())
                .orElseThrow(() -> new EntityNotFoundException("Book not found"));

        assertPersonCanBorrow(person);

        if (!Boolean.TRUE.equals(book.getActive())) {
            throw new IllegalStateException("Book is not active and cannot be loaned.");
        }

        // Reservation hold: if there are active reservations for this book, only the first
        // eligible reserver (queue head) may borrow it.
        enforceReservationHold(book, person);

        BookItem item = resolveRequestedItem(request, book);
        if (item == null) {
            int totalCopies = book.getCopyCount() == null ? 1 : book.getCopyCount();
            long activeLoans = loanRepository.countActiveLoansByBook(book);
            if (activeLoans >= totalCopies) {
                throw new IllegalStateException("No copies of this book are currently available.");
            }
        }

        int loanDays = resolveLoanDays(person);
        LocalDate dueDate = LocalDate.now(clock).plusDays(loanDays);
        if (holidayService != null) dueDate = holidayService.adjustDueDate(dueDate);
        BookLoan newLoan = BookLoan.builder()
                .person(person)
                .book(book)
                .bookItem(item)
                .loanDate(LocalDate.now(clock))
                .dueDate(dueDate)
                .status(LoanStatus.ON_LOAN)
                .notes(request.getNotes())
                .renewalCount(0)
                .build();

        BookLoan saved = loanRepository.save(newLoan);
        if (item != null) {
            item.setStatus(BookItemStatus.ON_LOAN);
            item.setUpdatedAt(java.time.Instant.now());
            bookItemRepository.save(item);
        }

        // If this person had an active reservation for this book, mark it fulfilled.
        reservationRepository.findFirstByPersonAndBookAndStatus(person, book, ReservationStatus.ACTIVE)
                .ifPresent(res -> {
                    res.setStatus(ReservationStatus.FULFILLED);
                    reservationRepository.save(res);
                });

        java.util.Map<String, Object> auditDetail = new java.util.HashMap<>();
        auditDetail.put("personId", person.getId());
        auditDetail.put("bookId", book.getId());
        auditDetail.put("bookItemId", item == null ? null : item.getId());
        recordLoanEvent(actor, "LOAN_CREATE", "BookLoan", String.valueOf(saved.getId()), auditDetail);
        notificationService.notifySafe(person.getEmail(), "LOAN_CREATED",
                "امانت ثبت شد",
                "کتاب «" + book.getTitle() + "» تا " + saved.getDueDate() + " برای شما امانت ثبت شد.",
                "BookLoan", saved.getId());
        return convertToDto(saved);
    }

    public BookLoanDto returnBook(Long loanId) {
        return returnBook(loanId, null, null);
    }

    public BookLoanDto returnBook(Long loanId, String actor) {
        return returnBook(loanId, actor, null);
    }

    public BookLoanDto returnBook(Long loanId, String actor, String reason) {
        BookLoan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (loan.getStatus() != LoanStatus.ON_LOAN && loan.getStatus() != LoanStatus.OVERDUE
                && loan.getStatus() != LoanStatus.LOST && loan.getStatus() != LoanStatus.CLAIMED_RETURNED) {
            throw new IllegalStateException("Only unresolved loans can be returned through this workflow.");
        }
        loan.setStatus(LoanStatus.RETURNED);
        loan.setReturnDate(LocalDate.now(clock));
        BookLoan saved = loanRepository.save(loan);
        if (saved.getBookItem() != null) {
            BookItem item = bookItemRepository.findByIdForUpdate(saved.getBookItem().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
            item.setStatus(BookItemStatus.AVAILABLE);
            item.setUpdatedAt(java.time.Instant.now());
            bookItemRepository.save(item);
        }

        // Notify next reservation in queue, if any.
        promoteReservationQueue(saved.getBook());

        java.util.Map<String, Object> returnAudit = new java.util.HashMap<>();
        returnAudit.put("personId", saved.getPerson().getId());
        returnAudit.put("bookId", saved.getBook().getId());
        if (reason != null && !reason.isBlank()) returnAudit.put("reason", reason.trim());
        recordLoanEvent(actor, "LOAN_RETURN", "BookLoan", String.valueOf(saved.getId()), returnAudit);
        notificationService.notifySafe(saved.getPerson().getEmail(), "LOAN_RETURNED",
                "بازگشت ثبت شد",
                "کتاب «" + saved.getBook().getTitle() + "» بازگشت داده شد.",
                "BookLoan", saved.getId());
        return convertToDto(saved);
    }

    /**
     * Records an operator's unresolved-loan outcome. ON_LOAN/OVERDUE cannot be set
     * manually; checkout and overdue scheduling own those transitions.
     *
     * DAMAGED means the physical copy has been returned but requires repair.
     * LOST and CLAIMED_RETURNED remain unresolved until the copy is physically recovered.
     */
    public BookLoanDto updateOperationalStatus(Long loanId, LoanStatus targetStatus,
                                               String actor, String reason) {
        if (targetStatus != LoanStatus.LOST && targetStatus != LoanStatus.DAMAGED
                && targetStatus != LoanStatus.CLAIMED_RETURNED) {
            throw new IllegalArgumentException(
                    "Only LOST, DAMAGED or CLAIMED_RETURNED can be recorded through this workflow");
        }
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("A reason of at most 500 characters is required");
        }

        BookLoan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (loan.getStatus() != LoanStatus.ON_LOAN && loan.getStatus() != LoanStatus.OVERDUE) {
            throw new IllegalStateException("Only ON_LOAN or OVERDUE loans can be marked with an operational outcome");
        }

        LoanStatus previousStatus = loan.getStatus();
        loan.setStatus(targetStatus);
        if (targetStatus == LoanStatus.DAMAGED) {
            loan.setReturnDate(LocalDate.now(clock));
        }

        BookItem item = loan.getBookItem();
        if (item != null) {
            BookItem lockedItem = bookItemRepository.findByIdForUpdate(item.getId())
                    .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
            if (targetStatus != LoanStatus.CLAIMED_RETURNED) {
                lockedItem.setStatus(targetStatus == LoanStatus.LOST
                        ? BookItemStatus.LOST : BookItemStatus.IN_REPAIR);
                lockedItem.setUpdatedAt(java.time.Instant.now());
                bookItemRepository.save(lockedItem);
            }
        }

        BookLoan saved = loanRepository.save(loan);
        recordLoanEvent(actor, "LOAN_OPERATIONAL_STATUS_CHANGED", "BookLoan",
                String.valueOf(saved.getId()), java.util.Map.of(
                        "previousStatus", previousStatus.name(),
                        "newStatus", targetStatus.name(),
                        "reason", reason.trim(),
                        "personId", saved.getPerson().getId(),
                        "bookId", saved.getBook().getId()));
        notificationService.notifySafe(saved.getPerson().getEmail(), "LOAN_STATUS_UPDATED",
                "وضعیت امانت به‌روزرسانی شد",
                "وضعیت امانت «" + saved.getBook().getTitle() + "» به " + targetStatus.name()
                        + " تغییر کرد. دلیل: " + reason.trim(),
                "BookLoan", saved.getId());
        return convertToDto(saved);
    }

    public Page<BookLoanDto> findAllFiltered(BookLoanFilterDto filter, Pageable pageable) {
        Page<BookLoan> loanPage = loanRepository.findAll(BookLoanSpecification.filter(filter), pageable);
        return loanPage.map(this::convertToDto);
    }

    public int markOverdueLoans() {
        List<BookLoan> overdue = loanRepository.findByStatusAndDueDateBefore(LoanStatus.ON_LOAN, LocalDate.now(clock));
        overdue.forEach(loan -> {
            loan.setStatus(LoanStatus.OVERDUE);
            notificationService.notifySafe(loan.getPerson().getEmail(), "LOAN_OVERDUE",
                    "امانت دیرکرد شده",
                    "کتاب «" + loan.getBook().getTitle() + "» دیرکرد شده است.",
                    "BookLoan", loan.getId());
        });
        loanRepository.saveAll(overdue);
        return overdue.size();
    }

    private final java.util.concurrent.atomic.AtomicBoolean overdueJobRunning = new java.util.concurrent.atomic.AtomicBoolean(false);
    private final java.util.concurrent.atomic.AtomicBoolean reminderJobRunning = new java.util.concurrent.atomic.AtomicBoolean(false);

    @Scheduled(cron = "${app.loan.overdue-cron:0 0 2 * * *}")
    public void scheduledMarkOverdue() {
        if (!overdueJobRunning.compareAndSet(false, true)) {
            log.warn("Skipping overdue-loan job: previous run still in progress");
            return;
        }
        try {
            int updated = markOverdueLoans();
            if (updated > 0) log.info("Marked {} loan(s) as OVERDUE", updated);
        } catch (Exception e) {
            log.error("Scheduled overdue-loan update failed: {}", e.getMessage(), e);
        } finally {
            overdueJobRunning.set(false);
        }
    }

    @Scheduled(cron = "${app.loan.reminder-cron:0 0 9 * * *}")
    public void scheduledDueReminders() {
        if (!reminderJobRunning.compareAndSet(false, true)) {
            log.warn("Skipping loan-reminder job: previous run still in progress");
            return;
        }
        try {
            int sent = sendDueSoonReminders();
            if (sent > 0) log.info("Sent {} due-soon loan reminder(s)", sent);
        } catch (Exception e) {
            log.error("Scheduled due-reminder job failed: {}", e.getMessage(), e);
        } finally {
            reminderJobRunning.set(false);
        }
    }

    public int sendDueSoonReminders() {
        LocalDate today = LocalDate.now(clock);
        LocalDate soon = today.plusDays(2);
        List<BookLoan> loans = loanRepository.findByStatusAndDueDateBetween(LoanStatus.ON_LOAN, today, soon);
        int count = 0;
        for (BookLoan loan : loans) {
            if (loan.getPerson() == null) continue;
            notificationService.notifySafe(loan.getPerson().getEmail(), "LOAN_DUE_SOON",
                    "یادآوری سررسید امانت",
                    "کتاب «" + (loan.getBook() != null ? loan.getBook().getTitle() : "") + "» تا " + loan.getDueDate() + " باید بازگردانده شود.",
                    "BookLoan", loan.getId());
            count++;
        }
        return count;
    }

    /**
     * Renew a loan using the effective policy for the member (membership plan or defaults).
     * Checks: not returned, not overdue, max renewals, outstanding fines block (if enabled),
     * and no active reservation queue by other members for the same title.
     */
    public BookLoanDto renewLoan(Long loanId, Integer maxRenewalsOverride, Integer renewalDaysOverride) {
        return renewLoan(loanId, maxRenewalsOverride, renewalDaysOverride, null);
    }

    public BookLoanDto renewLoan(Long loanId, Integer maxRenewalsOverride,
                                 Integer renewalDaysOverride, String actor) {
        BookLoan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (loan.getStatus() != LoanStatus.ON_LOAN) {
            throw new IllegalStateException("Only active, non-overdue loans can be renewed.");
        }
        Person person = loan.getPerson();
        assertPersonCanBorrow(person); // also blocks when fines/expired/blocked

        // block renewal if another person has an active reservation for same book
        List<Reservation> activeReservations = reservationRepository.findByBookAndStatusOrderByReservationDateAscIdAsc(loan.getBook(), ReservationStatus.ACTIVE);
        boolean reservedByOthers = activeReservations.stream()
                .anyMatch(r -> !Objects.equals(r.getPerson().getId(), person.getId()));
        if (reservedByOthers) {
            throw new IllegalStateException("This book has an active reservation queue and cannot be renewed.");
        }

        int maxRenewals = maxRenewalsOverride != null ? maxRenewalsOverride : resolveMaxRenewals(person);
        int renewalDays = renewalDaysOverride != null ? renewalDaysOverride : resolveLoanDays(person);
        int current = loan.getRenewalCount() == null ? 0 : loan.getRenewalCount();
        if (current >= Math.max(0, maxRenewals)) {
            throw new IllegalStateException("Renewal limit reached for this loan.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate base = loan.getDueDate() != null && loan.getDueDate().isAfter(today) ? loan.getDueDate() : today;
        LocalDate renewedDue = base.plusDays(Math.max(1, renewalDays));
        if (holidayService != null) renewedDue = holidayService.adjustDueDate(renewedDue);
        loan.setDueDate(renewedDue);
        loan.setRenewalCount(current + 1);
        loan.setLastRenewedAt(today);
        loan.setStatus(LoanStatus.ON_LOAN);
        BookLoan saved = loanRepository.save(loan);

        recordLoanEvent(actor, "LOAN_RENEW", "BookLoan", String.valueOf(saved.getId()),
                java.util.Map.of("personId", person.getId(), "renewalCount", saved.getRenewalCount()));
        notificationService.notifySafe(person.getEmail(), "LOAN_RENEWED",
                "تمدید انجام شد",
                "امانت کتاب «" + loan.getBook().getTitle() + "» تا " + saved.getDueDate() + " تمدید شد.",
                "BookLoan", saved.getId());
        return convertToDto(saved);
    }

    public BookLoanDto renewLoan(Long loanId) {
        return renewLoan(loanId, null, null);
    }

    /** Renew on behalf of a member (ownership enforced). */
    public BookLoanDto renewLoanForMember(Long loanId, Long personId) {
        return renewLoanForMember(loanId, personId, null);
    }

    public BookLoanDto renewLoanForMember(Long loanId, Long personId, String actor) {
        BookLoan loan = loanRepository.findByIdForUpdate(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (!Objects.equals(loan.getPerson().getId(), personId)) {
            throw new org.springframework.security.access.AccessDeniedException("Loan belongs to another member");
        }
        return renewLoan(loanId, null, null, actor);
    }

    public BookLoanDto convertToDto(BookLoan loan) {
        BookItem item = loan.getBookItem();
        Long workId = null;
        String workTitle = null;
        try {
            if (loan.getBook() != null && loan.getBook().getWork() != null) {
                workId = loan.getBook().getWork().getId();
                workTitle = loan.getBook().getWork().getTitle();
            }
        } catch (Exception ignored) { /* defensive */ }
        return BookLoanDto.builder()
                .id(loan.getId())
                .loanDate(loan.getLoanDate())
                .dueDate(loan.getDueDate())
                .returnDate(loan.getReturnDate())
                .status(loan.getStatus())
                .notes(loan.getNotes())
                .personId(loan.getPerson().getId())
                .personFirstName(loan.getPerson().getFirstName())
                .personLastName(loan.getPerson().getLastName())
                .bookId(loan.getBook().getId())
                .bookTitle(loan.getBook().getTitle())
                .renewalCount(loan.getRenewalCount() == null ? 0 : loan.getRenewalCount())
                .lastRenewedAt(loan.getLastRenewedAt())
                .bookItemId(item == null ? null : item.getId())
                .bookItemBarcode(item == null ? null : item.getBarcode())
                .workId(workId)
                .workTitle(workTitle)
                .build();
    }

    private void recordLoanEvent(String actor, String action, String entityType,
                                 String entityId, java.util.Map<String, Object> detail) {
        if (actor == null || actor.isBlank()) {
            auditEventService.recordSafe(null, action, entityType, entityId, detail);
            return;
        }
        // User-attributed circulation mutations and their audit entry must commit or roll back together.
        auditEventService.record(actor, action, entityType, entityId, detail);
    }

    private void assertPersonCanBorrow(Person person) {
        if (!Boolean.TRUE.equals(person.getActive())) {
            throw new IllegalStateException("Person is not active and cannot borrow books.");
        }
        // Expiry check: if membershipDate exists and a plan/setting defines a max duration, do not block here
        // (no expiry field yet); block when explicit membership expiry is set in future.
        if (person.getMembershipDate() != null && person.getMembershipDate().isAfter(LocalDate.now(clock))) {
            // future-dated membership is suspicious, but not a borrowing block by itself.
        }

        int maxActive = resolveMaxLoans(person);
        long active = loanRepository.countByPersonIdAndStatusIn(person.getId(), List.of(LoanStatus.ON_LOAN, LoanStatus.OVERDUE, LoanStatus.LOST, LoanStatus.CLAIMED_RETURNED));
        if (active >= maxActive) {
            throw new IllegalStateException("Member has reached the maximum number of active loans (" + maxActive + ").");
        }

        boolean blockOnFines = safeBoolSetting("loans.blockOnOutstandingFines", true);
        if (blockOnFines) {
            List<Fine> personFines = fineRepository.findByPersonIdOrderByCreatedAtDesc(person.getId());
            int outstanding = personFines.stream()
                    .filter(f -> f.getStatus() == FineStatus.OUTSTANDING || f.getStatus() == FineStatus.PARTIALLY_PAID)
                    .mapToInt(Fine::outstandingAmount)
                    .sum();
            int threshold = safeIntSetting("loans.outstandingFineBlockThreshold", 0);
            if (outstanding > threshold) {
                throw new IllegalStateException("Member has outstanding fines (" + outstanding + ") and cannot borrow/renew until settled.");
            }
        }
    }

    private void enforceReservationHold(Book book, Person borrower) {
        List<Reservation> queue = reservationRepository.findByBookAndStatusOrderByReservationDateAscIdAsc(book, ReservationStatus.ACTIVE);
        if (queue.isEmpty()) return;
        Reservation head = queue.get(0);
        if (Objects.equals(head.getPerson().getId(), borrower.getId())) {
            return; // borrower is the queue head
        }
        // if there are other active reservations, block non-head borrower
        throw new IllegalStateException("This book is reserved for another member in the reservation queue.");
    }

    private void promoteReservationQueue(Book book) {
        List<Reservation> queue = reservationRepository.findByBookAndStatusOrderByReservationDateAscIdAsc(book, ReservationStatus.ACTIVE);
        if (queue.isEmpty()) return;
        Reservation head = queue.get(0);
        head.setNotifiedAt(java.time.Instant.now());
        // Keep active; pickup window can be managed by staff/UI. Mark notified.
        reservationRepository.save(head);
        notificationService.notifySafe(head.getPerson().getEmail(), "RESERVATION_AVAILABLE",
                "کتاب رزرو شده آماده است",
                "کتاب «" + book.getTitle() + "» برای شما آماده تحویل است.",
                "Reservation", head.getId());
    }

    private int resolveLoanDays(Person person) {
        MembershipPlan plan = resolvePlan(person);
        if (plan != null && plan.getLoanDays() != null && plan.getLoanDays() > 0) return plan.getLoanDays();
        return safeIntSetting("loans.defaultLoanDays", DEFAULT_LOAN_DURATION_DAYS);
    }

    private int resolveMaxRenewals(Person person) {
        MembershipPlan plan = resolvePlan(person);
        if (plan != null && plan.getMaxRenewals() != null && plan.getMaxRenewals() >= 0) return plan.getMaxRenewals();
        return safeIntSetting("loans.defaultMaxRenewals", DEFAULT_MAX_RENEWALS);
    }

    private int resolveMaxLoans(Person person) {
        MembershipPlan plan = resolvePlan(person);
        if (plan != null && plan.getMaxLoans() != null && plan.getMaxLoans() > 0) return plan.getMaxLoans();
        return safeIntSetting("loans.defaultMaxActiveLoans", DEFAULT_MAX_ACTIVE_LOANS);
    }

    private int safeIntSetting(String key, int defaultValue) {
        try {
            if (appSettingService == null) return defaultValue;
            return Integer.parseInt(appSettingService.getValueOrDefault(key, String.valueOf(defaultValue)));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private boolean safeBoolSetting(String key, boolean defaultValue) {
        try {
            if (appSettingService == null) return defaultValue;
            return Boolean.parseBoolean(appSettingService.getValueOrDefault(key, String.valueOf(defaultValue)));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private MembershipPlan resolvePlan(Person person) {
        if (person.getMembershipPlan() != null) {
            MembershipPlan plan = person.getMembershipPlan();
            if (Boolean.TRUE.equals(plan.getActive())) return plan;
            return null;
        }
        // Fallback: try matching membershipType to plan code
        String type = person.getMembershipType();
        if (type == null || type.isBlank()) return null;
        return membershipPlanRepository.findByCodeIgnoreCase(type.trim())
                .filter(p -> Boolean.TRUE.equals(p.getActive()))
                .orElse(null);
    }

    private BookItem resolveRequestedItem(CreateLoanRequestDto request, Book book) {
        Long itemId = request.getBookItemId();
        String barcode = request.getBookItemBarcode() == null ? null : request.getBookItemBarcode().trim();
        List<BookItem> existing = bookItemRepository.findByBookIdOrderByIdAsc(book.getId());
        if (existing.isEmpty()) {
            if (itemId != null || (barcode != null && !barcode.isEmpty())) {
                throw new EntityNotFoundException("Book item not found");
            }
            return null;
        }
        if (loanRepository.countActiveTitleLevelLoansByBook(book) > 0) {
            throw new IllegalStateException(
                    "This book has active legacy title-level loans. Return those loans before using physical-copy checkout.");
        }
        if (itemId == null && (barcode == null || barcode.isEmpty())) {
            return bookItemRepository.findByBookIdAndActiveTrueAndStatusOrderByIdAsc(
                            book.getId(), BookItemStatus.AVAILABLE).stream()
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("No physical copy is currently available for loan."));
        }

        BookItem item;
        if (itemId != null) {
            item = bookItemRepository.findByIdForUpdate(itemId)
                    .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        } else {
            item = bookItemRepository.findByBarcodeForUpdate(barcode)
                    .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        }
        if (item.getBook() == null || !item.getBook().getId().equals(book.getId())) {
            throw new IllegalStateException("Book item does not belong to the selected book.");
        }
        if (!Boolean.TRUE.equals(item.getActive())) {
            throw new IllegalStateException("Book item is not active.");
        }
        if (item.getStatus() != BookItemStatus.AVAILABLE) {
            throw new IllegalStateException("Book item is not available for loan.");
        }
        if (barcode != null && !barcode.isEmpty() && !barcode.equals(item.getBarcode())) {
            throw new IllegalStateException("Book item id/barcode mismatch.");
        }
        return item;
    }
}
