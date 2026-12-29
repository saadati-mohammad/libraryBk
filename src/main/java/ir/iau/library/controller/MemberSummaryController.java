package ir.iau.library.controller;

import ir.iau.library.dto.*;
import ir.iau.library.entity.*;
import ir.iau.library.repository.*;
import ir.iau.library.service.EntityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/persons")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberSummaryController {
    private final PersonRepository personRepository;
    private final BookLoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final EntityMapper entityMapper;

    @GetMapping("/{id}/summary")
    public MemberProfileSummaryDto summary(@PathVariable Long id) {
        Person p = personRepository.findById(id).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Person not found"));
        List<BookLoan> loans = loanRepository.findByPersonIdOrderByLoanDateDesc(id);
        long activeLoans = loans.stream().filter(l -> l.getStatus() == LoanStatus.ON_LOAN
                || l.getStatus() == LoanStatus.OVERDUE || l.getStatus() == LoanStatus.LOST
                || l.getStatus() == LoanStatus.CLAIMED_RETURNED).count();
        long overdue = loans.stream().filter(l -> l.getStatus() == LoanStatus.OVERDUE).count();
        List<Reservation> reservations = reservationRepository.findTop50ByPersonIdOrderByReservationDateDescIdDesc(id);
        long activeRes = reservations.stream().filter(r -> r.getStatus() == ReservationStatus.ACTIVE).count();
        List<Fine> fines = fineRepository.findByPersonIdOrderByCreatedAtDesc(id);
        long outstanding = fines.stream().filter(f -> f.getStatus() == FineStatus.OUTSTANDING || f.getStatus() == FineStatus.PARTIALLY_PAID)
                .mapToLong(Fine::outstandingAmount).sum();
        MemberProfileSummaryDto dto = new MemberProfileSummaryDto();
        dto.setPerson(entityMapper.toDto(p));
        dto.setActiveLoans(activeLoans);
        dto.setOverdueLoans(overdue);
        dto.setActiveReservations(activeRes);
        dto.setOutstandingFineAmount(outstanding);
        dto.setBlocked(!Boolean.TRUE.equals(p.getActive()) || outstanding > 0);
        dto.setRecentLoans(loans.stream().limit(10).map(this::toLoanDto).toList());
        dto.setOutstandingFines(fines.stream().filter(f -> f.getStatus() == FineStatus.OUTSTANDING || f.getStatus() == FineStatus.PARTIALLY_PAID)
                .limit(20).map(FineDto::from).toList());
        return dto;
    }

    private BookLoanDto toLoanDto(BookLoan loan) {
        return BookLoanDto.builder()
                .id(loan.getId())
                .loanDate(loan.getLoanDate())
                .dueDate(loan.getDueDate())
                .returnDate(loan.getReturnDate())
                .status(loan.getStatus())
                .notes(loan.getNotes())
                .personId(loan.getPerson() != null ? loan.getPerson().getId() : null)
                .personFirstName(loan.getPerson() != null ? loan.getPerson().getFirstName() : null)
                .personLastName(loan.getPerson() != null ? loan.getPerson().getLastName() : null)
                .bookId(loan.getBook() != null ? loan.getBook().getId() : null)
                .bookTitle(loan.getBook() != null ? loan.getBook().getTitle() : null)
                .renewalCount(loan.getRenewalCount())
                .lastRenewedAt(loan.getLastRenewedAt())
                .build();
    }
}
