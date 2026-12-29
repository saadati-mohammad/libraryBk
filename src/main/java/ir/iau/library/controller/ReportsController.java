package ir.iau.library.controller;

import ir.iau.library.dto.BookLoanDto;
import ir.iau.library.dto.FineDto;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.FineRepository;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.repository.ReservationRepository;
import ir.iau.library.service.EntityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportsController {
    private final BookRepository books;
    private final PersonRepository people;
    private final BookLoanRepository loans;
    private final ReservationRepository reservations;
    private final FineRepository fines;
    private final BookItemRepository bookItems;
    private final EntityMapper entityMapper;

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("books", books.count());
        out.put("people", people.count());
        out.put("loansTotal", loans.count());
        out.put("loansActive", loans.countActiveLoans());
        out.put("loansLost", loans.countByStatus(LoanStatus.LOST));
        out.put("loansDamaged", loans.countByStatus(LoanStatus.DAMAGED));
        out.put("loansClaimedReturned", loans.countByStatus(LoanStatus.CLAIMED_RETURNED));
        out.put("loansOverdue", loans.countByStatus(LoanStatus.OVERDUE));
        out.put("reservationsActive", reservations.countByStatus(ir.iau.library.entity.ReservationStatus.ACTIVE));
        out.put("finesOutstanding", fines.countByStatus(FineStatus.OUTSTANDING));
        out.put("finesPartiallyPaid", fines.countByStatus(FineStatus.PARTIALLY_PAID));
        out.put("bookItems", bookItems.count());
        out.put("generatedAt", LocalDate.now().toString());
        return out;
    }

    @GetMapping("/circulation")
    public Map<String, Object> circulation() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalLoans", loans.count());
        out.put("onLoan", loans.countByStatus(LoanStatus.ON_LOAN));
        out.put("overdue", loans.countByStatus(LoanStatus.OVERDUE));
        out.put("lost", loans.countByStatus(LoanStatus.LOST));
        out.put("damaged", loans.countByStatus(LoanStatus.DAMAGED));
        out.put("claimedReturned", loans.countByStatus(LoanStatus.CLAIMED_RETURNED));
        out.put("returned", loans.countByStatus(LoanStatus.RETURNED));
        out.put("activeReservations", reservations.countByStatus(ir.iau.library.entity.ReservationStatus.ACTIVE));
        out.put("generatedAt", LocalDate.now().toString());
        return out;
    }

    @GetMapping("/overdue")
    public Map<String, Object> overdue(@RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "50") int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 200), Sort.by(Sort.Direction.DESC, "id"));
        var result = loans.findAll((root, q, cb) -> cb.equal(root.get("status"), LoanStatus.OVERDUE), pageable);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", result.getTotalElements());
        out.put("page", result.getNumber());
        out.put("size", result.getSize());
        // Keep payload lightweight and avoid lazy entity graph leakage.
        out.put("items", result.map(loan -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", loan.getId());
            m.put("loanDate", loan.getLoanDate());
            m.put("dueDate", loan.getDueDate());
            m.put("status", loan.getStatus() == null ? null : loan.getStatus().name());
            return m;
        }).getContent());
        return out;
    }

    @GetMapping("/fines/outstanding")
    public List<FineDto> outstandingFines(@RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "50") int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 200), Sort.by(Sort.Direction.DESC, "createdAt"));
        // show both OUTSTANDING and PARTIALLY_PAID
        List<FineDto> outstanding = fines.findByStatus(FineStatus.OUTSTANDING, pageable).map(FineDto::from).getContent();
        List<FineDto> partial = fines.findByStatus(FineStatus.PARTIALLY_PAID, pageable).map(FineDto::from).getContent();
        java.util.ArrayList<FineDto> merged = new java.util.ArrayList<>(outstanding.size() + partial.size());
        merged.addAll(outstanding);
        merged.addAll(partial);
        return merged;
    }
}
