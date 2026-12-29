package ir.iau.library.controller;

import ir.iau.library.entity.BookLoan;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ExtendedReportsController {
    private final BookLoanRepository loanRepository;
    private final BookRepository bookRepository;
    private final FineRepository fineRepository;
    private final AuditEventRepository auditEventRepository;
    private final InventorySessionRepository inventorySessionRepository;

    @GetMapping("/never-borrowed")
    public List<Map<String,Object>> neverBorrowed() {
        Set<Long> borrowedBookIds = loanRepository.findAll().stream()
                .map(l -> l.getBook() != null ? l.getBook().getId() : null)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        return bookRepository.findAll().stream()
                .filter(b -> b.getId() != null && !borrowedBookIds.contains(b.getId()))
                .limit(500)
                .map(b -> Map.<String,Object>of("id", b.getId(), "title", b.getTitle(), "author", b.getAuthor()==null?"":b.getAuthor()))
                .toList();
    }

    @GetMapping("/fines-summary")
    public Map<String,Object> finesSummary() {
        long outstanding = fineRepository.sumOutstandingAmount(
                List.of(FineStatus.OUTSTANDING, FineStatus.PARTIALLY_PAID));
        long waived = fineRepository.sumBalanceByStatus(FineStatus.WAIVED);
        return Map.of("totalFineAmount", fineRepository.sumTotalAmount(),
                "outstandingAmount", outstanding, "waivedAmount", waived,
                "count", fineRepository.count());
    }

    @GetMapping("/inventory-sessions")
    public Object inventorySessions() { return inventorySessionRepository.findAll(); }
}
