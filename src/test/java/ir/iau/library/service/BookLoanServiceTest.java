package ir.iau.library.service;

import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.dto.CreateLoanRequestDto;
import ir.iau.library.entity.Book;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.PersonRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the loan business rules. These are the highest-value rules in the
 * system: an inactive member must not borrow, and a book already on loan must not be
 * lent twice.
 */
@ExtendWith(MockitoExtension.class)
class BookLoanServiceTest {
    private static final LocalDate BUSINESS_TODAY = LocalDate.of(2026, 10, 13);
    private static final Clock BUSINESS_CLOCK = Clock.fixed(
            Instant.parse("2026-10-12T20:45:00Z"), ZoneId.of("Asia/Tehran"));

    @Mock
    private BookLoanRepository loanRepository;

    @Mock
    private PersonRepository personRepository;

    @Mock
    private BookRepository bookRepository;

    @Mock
    private ir.iau.library.repository.BookItemRepository bookItemRepository;

    @Mock
    private ir.iau.library.repository.FineRepository fineRepository;

    @Mock
    private ir.iau.library.repository.ReservationRepository reservationRepository;

    @Mock
    private ir.iau.library.repository.MembershipPlanRepository membershipPlanRepository;

    @Mock
    private AppSettingService appSettingService;

    @Mock
    private AuditEventService auditEventService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private BookLoanService service;

    private Person activePerson;
    private Book book;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "clock", BUSINESS_CLOCK);
        activePerson = Person.builder()
                .id(1L)
                .firstName("Ada")
                .lastName("Lovelace")
                .email("ada@example.com")
                .nationalId("1234567890")
                .active(true)
                .build();
        book = Book.builder()
                .id(2L)
                .title("Notes on the Analytical Engine")
                .copyCount(1)
                .active(true)
                .build();
    }

    @Test
    void createLoan_savesLoanWithDueDateAndOnLoanStatus() {
        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(2L);
        request.setNotes("first edition");

        when(personRepository.findById(1L)).thenReturn(Optional.of(activePerson));
        // createLoan now takes a pessimistic lock on the book, so it calls findByIdForUpdate.
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(book));
        when(loanRepository.countActiveLoansByBook(book)).thenReturn(0L);
        when(loanRepository.save(any(BookLoan.class))).thenAnswer(inv -> inv.getArgument(0));

        BookLoanDto result = service.createLoan(request);

        ArgumentCaptor<BookLoan> captor = ArgumentCaptor.forClass(BookLoan.class);
        verify(loanRepository).save(captor.capture());
        BookLoan saved = captor.getValue();

        assertThat(saved.getStatus()).isEqualTo(LoanStatus.ON_LOAN);
        assertThat(saved.getLoanDate()).isEqualTo(BUSINESS_TODAY);
        assertThat(saved.getDueDate()).isEqualTo(BUSINESS_TODAY.plusDays(14));
        assertThat(saved.getReturnDate()).isNull();
        assertThat(saved.getNotes()).isEqualTo("first edition");

        assertThat(result.getPersonId()).isEqualTo(1L);
        assertThat(result.getBookId()).isEqualTo(2L);
        assertThat(result.getStatus()).isEqualTo(LoanStatus.ON_LOAN);
    }

    @Test
    void createLoan_rejectsInactivePerson() {
        Person inactive = Person.builder()
                .id(1L)
                .email("ada@example.com")
                .nationalId("1234567890")
                .active(false)
                .build();

        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(2L);

        when(personRepository.findById(1L)).thenReturn(Optional.of(inactive));
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(book));

        assertThatThrownBy(() -> service.createLoan(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not active");

        verify(loanRepository, never()).save(any());
    }

    @Test
    void createLoan_rejectsPersonWithNoActiveFlag() {
        // A null flag must not NPE (previously `!person.getActive()` unboxed to a 500).
        Person nullFlag = Person.builder()
                .id(1L)
                .email("ada@example.com")
                .nationalId("1234567890")
                .active(null)
                .build();

        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(2L);

        when(personRepository.findById(1L)).thenReturn(Optional.of(nullFlag));
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(book));

        assertThatThrownBy(() -> service.createLoan(request))
                .isInstanceOf(IllegalStateException.class);

        verify(loanRepository, never()).save(any());
    }

    @Test
    void createLoan_rejectsBookWhenAllCopiesAreOnLoan() {
        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(2L);

        when(personRepository.findById(1L)).thenReturn(Optional.of(activePerson));
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(book));
        when(loanRepository.countActiveLoansByBook(book)).thenReturn(1L);

        assertThatThrownBy(() -> service.createLoan(request))
                .isInstanceOf(IllegalStateException.class);

        verify(loanRepository, never()).save(any());
    }

    @Test
    void createLoan_allowsAnotherCopyWhenAggregateInventoryHasCapacity() {
        book.setCopyCount(2);
        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(2L);

        when(personRepository.findById(1L)).thenReturn(Optional.of(activePerson));
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(book));
        when(loanRepository.countActiveLoansByBook(book)).thenReturn(1L);
        when(loanRepository.save(any(BookLoan.class))).thenAnswer(inv -> inv.getArgument(0));

        BookLoanDto result = service.createLoan(request);

        assertThat(result.getStatus()).isEqualTo(LoanStatus.ON_LOAN);
        ArgumentCaptor<BookLoan> savedLoan = ArgumentCaptor.forClass(BookLoan.class);
        verify(loanRepository).save(savedLoan.capture());
        assertThat(savedLoan.getValue().getStatus()).isEqualTo(LoanStatus.ON_LOAN);
    }

    @Test
    void createLoan_rejectsZeroCopyInventory() {
        book.setCopyCount(0);
        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(2L);

        when(personRepository.findById(1L)).thenReturn(Optional.of(activePerson));
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(book));
        when(loanRepository.countActiveLoansByBook(book)).thenReturn(0L);

        assertThatThrownBy(() -> service.createLoan(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No copies");
        verify(loanRepository, never()).save(any());
    }

    /**
     * Soft-deleted books keep their row so loan history survives, which means the loan path
     * must reject them explicitly — otherwise a deleted book could still be handed out.
     */
    @Test
    void createLoan_rejectsSoftDeletedBook() {
        Book inactive = Book.builder().id(2L).title("Deleted").active(false).build();

        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(2L);

        when(personRepository.findById(1L)).thenReturn(Optional.of(activePerson));
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> service.createLoan(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not active");

        verify(loanRepository, never()).save(any());
    }

    @Test
    void createLoan_throwsWhenPersonMissing() {
        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(99L);
        request.setBookId(2L);

        // Book is locked/fetched first (before person) to avoid REPEATABLE-READ snapshot races.
        when(bookRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(book));
        when(personRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createLoan(request))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void createLoan_throwsWhenBookMissing() {
        CreateLoanRequestDto request = new CreateLoanRequestDto();
        request.setPersonId(1L);
        request.setBookId(99L);

        when(bookRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createLoan(request))
                .isInstanceOf(EntityNotFoundException.class);

        verify(loanRepository, never()).save(any());
    }

    @Test
    void returnBook_marksLoanReturnedAndSetsReturnDate() {
        BookLoan loan = BookLoan.builder()
                .id(9L)
                .person(activePerson)
                .book(book)
                .loanDate(BUSINESS_TODAY.minusDays(3))
                .dueDate(BUSINESS_TODAY.plusDays(11))
                .status(LoanStatus.ON_LOAN)
                .build();

        when(loanRepository.findById(9L)).thenReturn(Optional.of(loan));
        when(loanRepository.save(any(BookLoan.class))).thenAnswer(inv -> inv.getArgument(0));

        BookLoanDto result = service.returnBook(9L);

        ArgumentCaptor<BookLoan> captor = ArgumentCaptor.forClass(BookLoan.class);
        verify(loanRepository).save(captor.capture());
        BookLoan saved = captor.getValue();

        assertThat(saved.getStatus()).isEqualTo(LoanStatus.RETURNED);
        assertThat(saved.getReturnDate()).isEqualTo(BUSINESS_TODAY);
        assertThat(result.getStatus()).isEqualTo(LoanStatus.RETURNED);
        assertThat(result.getReturnDate()).isEqualTo(BUSINESS_TODAY);
    }

    @Test
    void returnBook_rejectsAlreadyReturnedLoan() {
        BookLoan returned = BookLoan.builder()
                .id(9L)
                .person(activePerson)
                .book(book)
                .status(LoanStatus.RETURNED)
                .returnDate(BUSINESS_TODAY.minusDays(1))
                .build();

        when(loanRepository.findById(9L)).thenReturn(Optional.of(returned));

        assertThatThrownBy(() -> service.returnBook(9L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already been returned");

        verify(loanRepository, never()).save(any());
    }

    @Test
    void returnBook_throwsWhenLoanMissing() {
        when(loanRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.returnBook(404L))
                .isInstanceOf(EntityNotFoundException.class);

        verify(loanRepository, never()).save(any());
    }

    @Test
    void markOverdueLoans_flipsPastDueOnLoanLoansToOverdue() {
        BookLoan overdue = BookLoan.builder()
                .id(9L)
                .person(activePerson)
                .book(book)
                .loanDate(BUSINESS_TODAY.minusDays(20))
                .dueDate(BUSINESS_TODAY.minusDays(6))
                .status(LoanStatus.ON_LOAN)
                .build();

        when(loanRepository.findByStatusAndDueDateBefore(LoanStatus.ON_LOAN, BUSINESS_TODAY))
                .thenReturn(List.of(overdue));
        when(loanRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        int updated = service.markOverdueLoans();

        assertThat(updated).isEqualTo(1);
        assertThat(overdue.getStatus()).isEqualTo(LoanStatus.OVERDUE);
        verify(loanRepository).saveAll(any());
    }

    @Test
    void markOverdueLoans_isNoOpWhenNoneArePastDue() {
        when(loanRepository.findByStatusAndDueDateBefore(LoanStatus.ON_LOAN, BUSINESS_TODAY))
                .thenReturn(List.of());

        int updated = service.markOverdueLoans();

        assertThat(updated).isZero();
        verify(loanRepository).saveAll(List.of());
    }
}
