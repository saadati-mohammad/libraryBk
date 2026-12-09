package ir.iau.library.service;

import ir.iau.library.dto.MemberLoanDto;
import ir.iau.library.dto.MemberProfileDto;
import ir.iau.library.dto.MemberReservationDto;
import ir.iau.library.dto.UpdateMemberProfileDto;
import ir.iau.library.entity.MemberAccount;
import ir.iau.library.entity.Person;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.MemberAccountRepository;
import ir.iau.library.repository.ReservationRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.time.Clock;
import java.time.LocalDate;

@Service
@Transactional
@RequiredArgsConstructor
public class MemberAccountService {
    private final MemberAccountRepository accounts;
    private final BookLoanRepository loans;
    private final ReservationRepository reservations;
    private final ReservationService reservationService;
    private final Clock clock;

    public MemberProfileDto profile(String username) { return MemberProfileDto.from(member(username).getPerson()); }

    public MemberProfileDto updateProfile(String username, UpdateMemberProfileDto update) {
        Person person = member(username).getPerson();
        person.setPhone(update.phone() == null ? null : update.phone().strip());
        return MemberProfileDto.from(person);
    }

    public Page<MemberLoanDto> loans(String username, int page, int size) {
        Person person = member(username).getPerson();
        return loans.findByPersonIdOrderByLoanDateDescIdDesc(person.getId(),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50)))
                .map(MemberLoanDto::from);
    }

    public List<MemberReservationDto> reservations(String username) {
        Person person = member(username).getPerson();
        return reservations.findTop50ByPersonIdOrderByReservationDateDescIdDesc(person.getId()).stream()
                .map(MemberReservationDto::from).toList();
    }

    public MemberReservationDto reserve(String username, Long bookId) {
        Person person = member(username).getPerson();
        return MemberReservationDto.from(reservationService.createReservation(person.getId(), bookId,
                LocalDate.now(clock).plusDays(14)));
    }

    public void cancelReservation(String username, Long reservationId) {
        Person person = member(username).getPerson();
        reservationService.cancelReservationForPerson(reservationId, person.getId());
    }

    public ir.iau.library.dto.MemberLoanDto renewLoan(String username, Long loanId) {
        Person person = member(username).getPerson();
        ir.iau.library.entity.BookLoan loan = loans.findById(loanId)
                .orElseThrow(() -> new EntityNotFoundException("Loan not found"));
        if (!loan.getPerson().getId().equals(person.getId())) {
            throw new AccessDeniedException("Loan belongs to another member");
        }
        if (loan.getStatus() == ir.iau.library.entity.LoanStatus.RETURNED) {
            throw new IllegalStateException("Returned loans cannot be renewed.");
        }
        if (loan.getStatus() == ir.iau.library.entity.LoanStatus.OVERDUE) {
            throw new IllegalStateException("Overdue loans must be returned or resolved before renewal.");
        }
        int current = loan.getRenewalCount() == null ? 0 : loan.getRenewalCount();
        if (current >= 2) throw new IllegalStateException("Renewal limit reached for this loan.");
        LocalDate today = LocalDate.now(clock);
        LocalDate base = loan.getDueDate() != null && loan.getDueDate().isAfter(today) ? loan.getDueDate() : today;
        loan.setDueDate(base.plusDays(14));
        loan.setRenewalCount(current + 1);
        loan.setLastRenewedAt(today);
        loan.setStatus(ir.iau.library.entity.LoanStatus.ON_LOAN);
        return ir.iau.library.dto.MemberLoanDto.from(loans.save(loan));
    }

    private MemberAccount member(String username) {
        MemberAccount account = accounts.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new EntityNotFoundException("Member account not found"));
        if (!Boolean.TRUE.equals(account.getPerson().getActive())) {
            throw new AccessDeniedException("Member account is inactive");
        }
        return account;
    }
}
