package ir.iau.library.service;

import ir.iau.library.dto.BookItemDto;
import ir.iau.library.entity.Book;
import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import ir.iau.library.entity.LoanStatus;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookLoanRepository;
import ir.iau.library.repository.BookRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BookItemService {
    private final BookItemRepository items;
    private final BookRepository books;
    private final BookLoanRepository loans;
    private final AuditEventService auditEventService;

    @Transactional(readOnly = true)
    public List<BookItemDto> listForBook(Long bookId) {
        return items.findByBookIdOrderByIdAsc(bookId).stream().map(BookItemDto::from).toList();
    }

    @Transactional(readOnly = true)
    public BookItemDto getByBarcode(String barcode) {
        BookItem item = items.findByBarcode(barcode == null ? "" : barcode.trim())
                .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        return BookItemDto.from(item);
    }

    @Transactional
    public BookItemDto create(Long bookId, String barcode, String locationCode, String conditionNote) {
        return create(bookId, barcode, locationCode, conditionNote, null);
    }

    @Transactional
    public BookItemDto create(Long bookId, String barcode, String locationCode,
                              String conditionNote, String actor) {
        if (bookId == null || bookId <= 0) {
            throw new IllegalArgumentException("A valid bookId is required");
        }
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new EntityNotFoundException("Book not found"));
        String normalized = barcode == null ? "" : barcode.trim();
        if (normalized.isEmpty() || normalized.length() > 64) {
            throw new IllegalArgumentException("barcode must contain 1 to 64 characters");
        }
        if (items.existsByBarcode(normalized)) {
            throw new IllegalStateException("Item barcode already exists");
        }
        BookItem item = BookItem.builder()
                .book(book)
                .barcode(normalized)
                .status(BookItemStatus.AVAILABLE)
                .locationCode(normalizeOptional(locationCode))
                .conditionNote(normalizeOptional(conditionNote))
                .active(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        BookItem saved = items.save(item);
        record(actor, "BOOK_ITEM_CREATED", saved, Map.of("bookId", bookId, "barcode", normalized));
        return BookItemDto.from(saved);
    }

    @Transactional
    public BookItemDto updateStatus(Long itemId, BookItemStatus status, String conditionNote) {
        return updateStatus(itemId, status, conditionNote, null);
    }

    @Transactional
    public BookItemDto updateStatus(Long itemId, BookItemStatus status, String conditionNote, String actor) {
        BookItem item = items.findByIdForUpdate(itemId)
                .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        if (!Boolean.TRUE.equals(item.getActive())) {
            throw new IllegalStateException("Inactive items cannot be edited");
        }
        if (item.getStatus() == BookItemStatus.ON_LOAN
                || loans.existsByBookItemIdAndStatusIn(itemId, List.of(LoanStatus.ON_LOAN, LoanStatus.OVERDUE, LoanStatus.LOST, LoanStatus.CLAIMED_RETURNED))) {
            throw new IllegalStateException("The physical item is linked to an active loan; use the return workflow");
        }
        if (status == BookItemStatus.ON_LOAN || status == BookItemStatus.WITHDRAWN) {
            throw new IllegalArgumentException("ON_LOAN and WITHDRAWN are managed by circulation and withdrawal workflows");
        }
        if (status != null) {
            item.setStatus(status);
        }
        if (conditionNote != null) {
            item.setConditionNote(conditionNote.trim());
        }
        item.setUpdatedAt(Instant.now());
        BookItem saved = items.save(item);
        Map<String, Object> detail = new HashMap<>();
        detail.put("status", saved.getStatus().name());
        detail.put("conditionNoteChanged", conditionNote != null);
        record(actor, "BOOK_ITEM_UPDATED", saved, detail);
        return BookItemDto.from(saved);
    }

    @Transactional
    public void delete(Long itemId) {
        delete(itemId, null);
    }

    @Transactional
    public void delete(Long itemId, String actor) {
        BookItem item = items.findByIdForUpdate(itemId)
                .orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        if (item.getStatus() == BookItemStatus.ON_LOAN
                || loans.existsByBookItemIdAndStatusIn(itemId, List.of(LoanStatus.ON_LOAN, LoanStatus.OVERDUE, LoanStatus.LOST, LoanStatus.CLAIMED_RETURNED))) {
            throw new IllegalStateException("An item linked to an active loan cannot be withdrawn");
        }
        if (!Boolean.TRUE.equals(item.getActive())) {
            return;
        }
        item.setActive(false);
        item.setStatus(BookItemStatus.WITHDRAWN);
        item.setUpdatedAt(Instant.now());
        BookItem saved = items.save(item);
        record(actor, "BOOK_ITEM_WITHDRAWN", saved, Map.of("barcode", saved.getBarcode()));
    }

    /**
     * Deterministic reconciliation: create missing physical-item rows for a book based on copyCount.
     * Existing items are never modified or guessed. Historical title-level loans remain unassigned.
     * Barcodes are stable: BK-<bookId>-<sequence>.
     */
    @Transactional
    public List<BookItemDto> reconcileForBook(Long bookId) {
        return reconcileForBook(bookId, null);
    }

    @Transactional
    public List<BookItemDto> reconcileForBook(Long bookId, String actor) {
        Book book = books.findByIdForUpdate(bookId)
                .orElseThrow(() -> new EntityNotFoundException("Book not found"));
        int desired = book.getCopyCount() == null ? 0 : Math.max(0, book.getCopyCount());
        List<BookItem> existing = items.findByBookIdOrderByIdAsc(bookId);
        int activeCount = (int) existing.stream().filter(existingItem -> Boolean.TRUE.equals(existingItem.getActive())).count();
        int created = 0;
        for (int seq = activeCount + 1; seq <= desired; seq++) {
            String candidate = "BK-" + book.getId() + "-" + seq;
            int suffix = seq;
            while (items.existsByBarcode(candidate)) {
                suffix++;
                candidate = "BK-" + book.getId() + "-" + suffix;
                if (suffix > desired + 1000) {
                    throw new IllegalStateException("Unable to allocate deterministic barcode");
                }
            }
            BookItem item = BookItem.builder()
                    .book(book)
                    .barcode(candidate)
                    .status(BookItemStatus.AVAILABLE)
                    .active(true)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            items.save(item);
            created++;
        }
        if (created > 0) {
            record(actor, "BOOK_ITEMS_RECONCILED", null, Map.of(
                    "bookId", bookId, "desiredCount", desired, "createdCount", created));
        }
        return items.findByBookIdOrderByIdAsc(bookId).stream().map(BookItemDto::from).toList();
    }

    private void record(String actor, String action, BookItem item, Map<String, Object> detail) {
        if (actor == null || actor.isBlank()) {
            return; // Backward-compatible internal/service invocations are not attributed to an HTTP user.
        }
        auditEventService.record(actor, action, "BookItem",
                item == null ? "book:" + detail.get("bookId") : String.valueOf(item.getId()), detail);
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
