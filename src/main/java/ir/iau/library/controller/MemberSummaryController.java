package ir.iau.library.controller;

import ir.iau.library.dto.MemberProfileSummaryDto;
import ir.iau.library.dto.PersonDto;
import ir.iau.library.entity.*;
import ir.iau.library.repository.*;
import ir.iau.library.service.EntityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/persons")
@RequiredArgsConstructor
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
        long activeLoans = loans.stream().filter(l -> l.getStatus() == LoanStatus.ON_LOAN || l.getStatus() == LoanStatus.OVERDUE).count();
        long overdue = loans.stream().filter(l -> l.getStatus() == LoanStatus.OVERDUE).count();
        List<Reservation> reservations = reservationRepository.findByPersonIdOrderByReservationDateDesc(id);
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
        dto.setRecentLoans(loans.stream().limit(10).map(entityMapper::toDto).toList());
        dto.setOutstandingFines(fines.stream().filter(f -> f.getStatus() == FineStatus.OUTSTANDING || f.getStatus() == FineStatus.PARTIALLY_PAID)
                .limit(20).map(entityMapper::toDto).toList());
        return dto;
    }
}
