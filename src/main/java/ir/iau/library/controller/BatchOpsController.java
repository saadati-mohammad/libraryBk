package ir.iau.library.controller;

import ir.iau.library.dto.BatchBookItemLocationRequest;
import ir.iau.library.dto.BatchBookItemStatusRequest;
import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.service.AuditEventService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/batch")
@RequiredArgsConstructor
public class BatchOpsController {
    private final BookItemRepository bookItemRepository;
    private final BookLoanRepository bookLoanRepository;
    private final AuditEventService auditEventService;

    @PostMapping("/items/status")
    @Transactional
    public Map<String, Object> updateStatus(@Valid @RequestBody BatchBookItemStatusRequest body,
                                            Authentication authentication) {
        if (body.status() == BookItemStatus.ON_LOAN) {
            throw new IllegalArgumentException("ON_LOAN can only be set by the circulation workflow");
        }
        List<BookItem> items = requireAllItems(body.ids());
        for (BookItem item : items) {
            assertNotOnLoan(item);
            if (!Boolean.TRUE.equals(item.getActive())) {
                throw new IllegalStateException("Inactive items cannot be changed in a batch");
            }
        }

        Instant now = Instant.now();
        for (BookItem item : items) {
            item.setStatus(body.status());
            if (body.status() == BookItemStatus.WITHDRAWN) {
                item.setActive(false);
            }
            item.setUpdatedAt(now);
        }
        bookItemRepository.saveAll(items);
        auditEventService.record(authentication.getName(), "BOOK_ITEMS_BATCH_STATUS",
                "BookItemBatch", String.valueOf(items.size()),
                Map.of("itemIds", body.ids(), "status", body.status().name()));
        return Map.of("updated", items.size());
    }

    @PostMapping("/items/location")
    @Transactional
    public Map<String, Object> updateLocation(@Valid @RequestBody BatchBookItemLocationRequest body,
                                              Authentication authentication) {
        List<BookItem> items = requireAllItems(body.ids());
        for (BookItem item : items) {
            assertNotOnLoan(item);
            if (!Boolean.TRUE.equals(item.getActive())) {
                throw new IllegalStateException("Inactive items cannot be moved in a batch");
            }
        }

        String location = body.locationCode().trim();
        Instant now = Instant.now();
        for (BookItem item : items) {
            item.setLocationCode(location);
            item.setUpdatedAt(now);
        }
        bookItemRepository.saveAll(items);
        auditEventService.record(authentication.getName(), "BOOK_ITEMS_BATCH_LOCATION",
                "BookItemBatch", String.valueOf(items.size()),
                Map.of("itemIds", body.ids(), "locationCode", location));
        return Map.of("updated", items.size());
    }

    private List<BookItem> requireAllItems(List<Long> ids) {
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new IllegalArgumentException("Duplicate item identifiers are not allowed");
        }
        List<BookItem> items = new ArrayList<>(bookItemRepository.findAllByIdForUpdate(ids));
        if (items.size() != ids.size()) {
            throw new EntityNotFoundException("One or more selected book items do not exist");
        }
        return items;
    }

    private void assertNotOnLoan(BookItem item) {
        if (item.getStatus() == BookItemStatus.ON_LOAN
                || bookLoanRepository.existsByBookItemIdAndStatusIn(
                        item.getId(), List.of(LoanStatus.ON_LOAN, LoanStatus.OVERDUE, LoanStatus.LOST, LoanStatus.CLAIMED_RETURNED))) {
            throw new IllegalStateException("An item linked to an active loan cannot be changed in a batch");
        }
    }
}
