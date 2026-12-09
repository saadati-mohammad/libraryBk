package ir.iau.library.service;

import ir.iau.library.entity.Book;
import ir.iau.library.entity.BookItem;
import ir.iau.library.entity.BookItemStatus;
import ir.iau.library.repository.BookItemRepository;
import ir.iau.library.repository.BookRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookItemService {
    private final BookItemRepository items;
    private final BookRepository books;

    @Transactional(readOnly = true)
    public List<BookItem> listForBook(Long bookId) { return items.findByBookIdOrderByIdAsc(bookId); }

    @Transactional
    public BookItem create(Long bookId, String barcode, String locationCode, String conditionNote) {
        Book book = books.findById(bookId).orElseThrow(() -> new EntityNotFoundException("Book not found"));
        String normalized = barcode == null ? "" : barcode.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException("barcode is required");
        if (items.existsByBarcode(normalized)) throw new IllegalStateException("Item barcode already exists");
        BookItem item = BookItem.builder()
                .book(book)
                .barcode(normalized)
                .status(BookItemStatus.AVAILABLE)
                .locationCode(locationCode)
                .conditionNote(conditionNote)
                .active(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        return items.save(item);
    }

    @Transactional
    public BookItem updateStatus(Long itemId, BookItemStatus status, String conditionNote) {
        BookItem item = items.findById(itemId).orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        if (status != null) item.setStatus(status);
        if (conditionNote != null) item.setConditionNote(conditionNote);
        item.setUpdatedAt(Instant.now());
        return items.save(item);
    }

    @Transactional
    public void delete(Long itemId) {
        BookItem item = items.findById(itemId).orElseThrow(() -> new EntityNotFoundException("Book item not found"));
        item.setActive(false);
        item.setStatus(BookItemStatus.WITHDRAWN);
        item.setUpdatedAt(Instant.now());
        items.save(item);
    }

    /**
     * Deterministic reconciliation: create missing physical-item rows for a book based on copyCount.
     * Existing items are never modified or guessed. Historical title-level loans remain unassigned.
     * Barcodes are stable: BK-<bookId>-<sequence>.
     */
    @Transactional
    public List<BookItem> reconcileForBook(Long bookId) {
        Book book = books.findById(bookId).orElseThrow(() -> new EntityNotFoundException("Book not found"));
        int desired = book.getCopyCount() == null ? 0 : Math.max(0, book.getCopyCount());
        List<BookItem> existing = items.findByBookIdOrderByIdAsc(bookId);
        int existingCount = existing.size();
        for (int seq = existingCount + 1; seq <= desired; seq++) {
            String barcode = "BK-" + book.getId() + "-" + seq;
            // If a deterministic barcode was taken by another row (unlikely), skip to next suffix.
            String candidate = barcode;
            int suffix = seq;
            while (items.existsByBarcode(candidate)) {
                suffix++;
                candidate = "BK-" + book.getId() + "-" + suffix;
                if (suffix > desired + 1000) throw new IllegalStateException("Unable to allocate deterministic barcode");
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
        }
        return items.findByBookIdOrderByIdAsc(bookId);
    }
}
