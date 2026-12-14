package ir.iau.library.service;

import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookLoan;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookLoanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * #32 - Assign legacy loans (book-only) to a deterministic book item when possible.
 */
@Service
@RequiredArgsConstructor
public class LoanHistoryBackfillService {
    private final BookLoanRepository loanRepository;
    private final BookItemRepository bookItemRepository;

    @Transactional
    public Map<String, Object> backfill() {
        List<BookLoan> all = loanRepository.findAll();
        int assigned = 0;
        int skipped = 0;
        List<Map<String, Object>> mismatches = new ArrayList<>();
        for (BookLoan loan : all) {
            if (loan.getBookItem() != null || loan.getBook() == null) { skipped++; continue; }
            List<BookItem> items = bookItemRepository.findByBookIdOrderByIdAsc(loan.getBook().getId());
            if (items.isEmpty()) {
                mismatches.add(Map.of("loanId", loan.getId(), "bookId", loan.getBook().getId(), "reason", "NO_ITEM"));
                continue;
            }
            // Deterministic: pick the first item (lowest id). Better mapping can use barcode/copy rules.
            loan.setBookItem(items.get(0));
            loanRepository.save(loan);
            assigned++;
        }
        return Map.of("assigned", assigned, "skipped", skipped, "mismatches", mismatches);
    }
}
