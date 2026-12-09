package ir.iau.library.service;

import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.dto.BookLoanFilterDto;
import ir.iau.library.dto.CreateLoanRequestDto;
import ir.iau.library.entity.Book;
import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.specification.BookLoanSpecification;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Clock;
import java.util.List;

@Service
@Transactional
@Slf4j
public class BookLoanService {

    @Autowired
    private BookLoanRepository loanRepository;
    @Autowired private PersonRepository personRepository;
    @Autowired private BookRepository bookRepository;
    @Autowired private BookItemRepository bookItemRepository;
    @Autowired private Clock clock = Clock.systemDefaultZone();

    private static final int LOAN_DURATION_DAYS = 14;

    public BookLoanDto createLoan(CreateLoanRequestDto request) {
        Person person = personRepository.findById(request.getPersonId())
                .orElseThrow(() -> new EntityNotFoundException("Person not found"));
        // Pessimistic lock on the book so the availability check and the insert below
        // are atomic: two concurrent requests for the same book cannot both succeed.
        Book book = bookRepository.findByIdForUpdate(request.getBookId())
                .orElseThrow(() -> new EntityNotFoundException("Book not found"));

        // Business rule: Person must be active
        if (!Boolean.TRUE.equals(person.getActive())) {
            throw new IllegalStateException("Person is not active and cannot borrow books.");
        }

        // Business rule: a soft-deleted (inactive) book cannot be loaned. BookService
        // deleteBookById only flips this flag, so without this check a deleted book could
        // still be handed out by id.
        if (!Boolean.TRUE.equals(book.getActive())) {
            throw new IllegalStateException("Book is not active and cannot be loaned.");
        }

        BookItem item = resolveRequestedItem(request, book);

        // If a specific physical item is selected, item availability is the source of truth.
        // Otherwise keep legacy aggregate title-level capacity check.
        if (item == null) {
            int totalCopies = book.getCopyCount() == null ? 1 : book.getCopyCount();
            long activeLoans = loanRepository.countActiveLoansByBook(book);
            if (activeLoans >= totalCopies) {
                throw new IllegalStateException("No copies of this book are currently available.");
            }
        }

        BookLoan newLoan = BookLoan.builder()
                .person(person)
                .book(book)
                .bookItem(item)
                .loanDate(LocalDate.now(clock))
                .dueDate(LocalDate.now(clock).plusDays(LOAN_DURATION_DAYS))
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
        return convertToDto(saved);
    }

    public BookLoanDto returnBook(Long loanId) {
        BookLoan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));

        if (loan.getStatus() == LoanStatus.RETURNED) {
            throw new IllegalStateException("This book has already been returned.");
        }

        loan.setStatus(LoanStatus.RETURNED);
        loan.setReturnDate(LocalDate.now(clock));
        BookLoan saved = loanRepository.save(loan);
        if (saved.getBookItem() != null) {
            BookItem item = saved.getBookItem();
            item.setStatus(BookItemStatus.AVAILABLE);
            item.setUpdatedAt(java.time.Instant.now());
            bookItemRepository.save(item);
        }
        return convertToDto(saved);
    }

    public Page<BookLoanDto> findAllFiltered(BookLoanFilterDto filter, Pageable pageable) {
        Page<BookLoan> loanPage = loanRepository.findAll(BookLoanSpecification.filter(filter), pageable);
        return loanPage.map(this::convertToDto);
    }

    /**
     * Flips every loan that is still {@code ON_LOAN} past its due date to {@code OVERDUE}
     * and returns the number updated. Until this ran, the {@code OVERDUE} status existed
     * but was never applied, so an overdue loan stayed {@code ON_LOAN} forever and the UI
     * never surfaced it as overdue. Availability is unaffected: the active-loan query
     * already treats {@code ON_LOAN} and {@code OVERDUE} alike.
     */
    public int markOverdueLoans() {
        List<BookLoan> overdue = loanRepository.findByStatusAndDueDateBefore(LoanStatus.ON_LOAN, LocalDate.now(clock));
        overdue.forEach(loan -> loan.setStatus(LoanStatus.OVERDUE));
        loanRepository.saveAll(overdue);
        return overdue.size();
    }

    /**
     * Daily job: update {@code ON_LOAN} loans past their due date to {@code OVERDUE}.
     */
    @Scheduled(cron = "${app.loan.overdue-cron:0 0 2 * * *}")
    public void scheduledMarkOverdue() {
        try {
            int updated = markOverdueLoans();
            if (updated > 0) {
                log.info("Marked {} loan(s) as OVERDUE", updated);
            }
        } catch (Exception e) {
            // Never let a scheduled failure propagate and stop future executions.
            log.error("Scheduled overdue-loan update failed: {}", e.getMessage(), e);
        }
    }

    /**
     * Maps a loan entity to its read model. Public because the dashboard summary reuses it
     * for its "recent loans" list: keeping one mapping avoids the two drifting apart.
     */
    public BookLoanDto renewLoan(Long loanId, int maxRenewals, int renewalDays) {
        BookLoan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (loan.getStatus() == LoanStatus.RETURNED) {
            throw new IllegalStateException("Returned loans cannot be renewed.");
        }
        if (loan.getStatus() == LoanStatus.OVERDUE) {
            throw new IllegalStateException("Overdue loans must be returned or resolved before renewal.");
        }
        int current = loan.getRenewalCount() == null ? 0 : loan.getRenewalCount();
        if (current >= Math.max(0, maxRenewals)) {
            throw new IllegalStateException("Renewal limit reached for this loan.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate base = loan.getDueDate() != null && loan.getDueDate().isAfter(today) ? loan.getDueDate() : today;
        loan.setDueDate(base.plusDays(Math.max(1, renewalDays)));
        loan.setRenewalCount(current + 1);
        loan.setLastRenewedAt(today);
        loan.setStatus(LoanStatus.ON_LOAN);
        return convertToDto(loanRepository.save(loan));
    }

    public BookLoanDto renewLoan(Long loanId) {
        return renewLoan(loanId, 2, LOAN_DURATION_DAYS);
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

    /**
     * Resolve optional copy-level binding. Legacy title-level loans remain valid when no item is specified.
     * If an item is specified, it must belong to the same book and be available.
     */
    private BookItem resolveRequestedItem(CreateLoanRequestDto request, Book book) {
        Long itemId = request.getBookItemId();
        String barcode = request.getBookItemBarcode() == null ? null : request.getBookItemBarcode().trim();
        if (itemId == null && (barcode == null || barcode.isEmpty())) return null;

        BookItem item;
        if (itemId != null) {
            item = bookItemRepository.findById(itemId)
                    .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        } else {
            item = bookItemRepository.findByBarcode(barcode)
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
        // Ensure barcode matches if both provided
        if (barcode != null && !barcode.isEmpty() && !barcode.equals(item.getBarcode())) {
            throw new IllegalStateException("Book item id/barcode mismatch.");
        }
        return item;
    }
}
