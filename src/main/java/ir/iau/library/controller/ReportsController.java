package ir.iau.library.controller;

import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.FineRepository;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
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

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("books", books.count());
        out.put("people", people.count());
        out.put("loansTotal", loans.count());
        out.put("loansActive", loans.countByStatus(LoanStatus.ON_LOAN));
        out.put("loansOverdue", loans.countByStatus(LoanStatus.OVERDUE));
        out.put("reservationsActive", reservations.countByStatus(ir.iau.library.entity.ReservationStatus.ACTIVE));
        out.put("finesOutstanding", fines.countByStatus(ir.iau.library.entity.FineStatus.OUTSTANDING));
        out.put("bookItems", bookItems.count());
        out.put("generatedAt", LocalDate.now().toString());
        return out;
    }
}
