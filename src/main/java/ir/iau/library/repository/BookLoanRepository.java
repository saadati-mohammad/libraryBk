package ir.iau.library.repository;

import ir.iau.library.entity.Book;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.LoanStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
@Repository
public interface BookLoanRepository extends JpaRepository<BookLoan, Long>, JpaSpecificationExecutor<BookLoan> {
    List<BookLoan> findByStatus(LoanStatus status);
    boolean existsByBookItemIdAndStatusIn(Long bookItemId, java.util.Collection<LoanStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT bl FROM BookLoan bl JOIN FETCH bl.person JOIN FETCH bl.book WHERE bl.id = :id")
    java.util.Optional<BookLoan> findByIdForUpdate(@Param("id") Long id);
    @EntityGraph(attributePaths = "book")
    Page<BookLoan> findByPersonIdOrderByLoanDateDescIdDesc(Long personId, Pageable pageable);

    @EntityGraph(attributePaths = {"book", "person"})
    List<BookLoan> findByPersonIdOrderByLoanDateDesc(Long personId);
    @Query("SELECT COUNT(bl) FROM BookLoan bl WHERE bl.book = :book AND bl.bookItem IS NULL AND bl.status IN ('ON_LOAN', 'OVERDUE', 'LOST', 'CLAIMED_RETURNED')")
    long countActiveTitleLevelLoansByBook(@Param("book") Book book);

    /** Number of copies of this title currently out, including overdue loans. */
    @Query("SELECT COUNT(bl) FROM BookLoan bl WHERE bl.book = :book AND bl.status IN ('ON_LOAN', 'OVERDUE', 'LOST', 'CLAIMED_RETURNED')")
    long countActiveLoansByBook(@Param("book") Book book);

    /**
     * Loans still marked {@code ON_LOAN} whose due date has passed. Used by the daily
     * overdue job to flip them to {@code OVERDUE}. A loan due today is not yet overdue,
     * hence {@code dueDate < today}.
     */
    List<BookLoan> findByStatusAndDueDateBefore(LoanStatus status, LocalDate date);

    /** Loans that are currently out: on loan or already flagged overdue. */
    @Query("SELECT COUNT(bl) FROM BookLoan bl WHERE bl.status IN ('ON_LOAN', 'OVERDUE', 'LOST', 'CLAIMED_RETURNED')")
    long countActiveLoans();

    /** Loans in a given state (used by the dashboard for the overdue count). */
    long countByStatus(LoanStatus status);

    /** Count loans for a person in any of the given statuses (active-loan cap). */
    long countByPersonIdAndStatusIn(Long personId, java.util.Collection<LoanStatus> statuses);

    /**
     * The newest loans with their member and book joined, for the dashboard. Bounded by the
     * caller's {@link Pageable} so the whole table is never materialized.
     */
    @Query("SELECT bl FROM BookLoan bl JOIN FETCH bl.person JOIN FETCH bl.book ORDER BY bl.id DESC")
    List<BookLoan> findRecentLoans(Pageable pageable);

    /**
     * Loan counts grouped by calendar month from {@code from} onwards, as
     * {@code [year, month, count]} rows. YEAR/MONTH are standard JPQL functions and work on
     * both H2 and MySQL.
     */
    @Query("SELECT YEAR(bl.loanDate), MONTH(bl.loanDate), COUNT(bl) FROM BookLoan bl " +
            "WHERE bl.loanDate >= :from " +
            "GROUP BY YEAR(bl.loanDate), MONTH(bl.loanDate) " +
            "ORDER BY YEAR(bl.loanDate), MONTH(bl.loanDate)")
    List<Object[]> countLoansByMonth(@Param("from") LocalDate from);

    @EntityGraph(attributePaths = {"person", "book"})
    List<BookLoan> findByStatusAndDueDateBetween(LoanStatus status, LocalDate from, LocalDate to);
}
