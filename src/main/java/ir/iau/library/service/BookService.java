package ir.iau.library.service;

import ir.iau.library.dto.BookFilterDto;
import ir.iau.library.dto.PublicCategoryDto;
import ir.iau.library.entity.Book;
import ir.iau.library.entity.Work;
import ir.iau.library.repository.BookRepository;
import ir.iau.library.repository.WorkRepository;
import ir.iau.library.specification.BookSpecification;
import ir.iau.library.util.PersianSearchNormalizer;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.List;

@Service
@Transactional
public class BookService {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private WorkRepository workRepository;

    public Page<Book> findAllFiltered(BookFilterDto filter, Pageable pageable) { // تغییر نوع فیلتر
        return bookRepository.findAll(BookSpecification.filter(filter), pageable);
    }

    /** Public search over safe discovery fields. Internal shelf/location fields are never filters here. */
    public Page<Book> findPublic(String query, String subject, Pageable pageable) {
        String term = PersianSearchNormalizer.normalize(query);
        String category = PersianSearchNormalizer.normalize(subject);
        Specification<Book> spec = (root, criteria, cb) -> {
            Predicate active = cb.isTrue(root.get("active"));
            Predicate search = cb.conjunction();
            if (!term.isBlank()) {
                String pattern = "%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                search = cb.or(
                        cb.like(PersianSearchNormalizer.normalize(cb, root.get("title")), pattern, '\\'),
                        cb.like(PersianSearchNormalizer.normalize(cb, root.get("author")), pattern, '\\'),
                        cb.like(PersianSearchNormalizer.normalize(cb, root.get("publisher")), pattern, '\\'),
                        cb.like(PersianSearchNormalizer.normalize(cb, root.get("subject")), pattern, '\\'),
                        cb.like(PersianSearchNormalizer.normalize(cb, root.get("isbn10")), pattern, '\\'),
                        cb.like(PersianSearchNormalizer.normalize(cb, root.get("isbn13")), pattern, '\\'));
                if (pageable.getSort().isUnsorted()) {
                    String prefix = term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                    var title = PersianSearchNormalizer.normalize(cb, root.get("title"));
                    var author = PersianSearchNormalizer.normalize(cb, root.get("author"));
                    var subjectField = PersianSearchNormalizer.normalize(cb, root.get("subject"));
                    var relevance = cb.<Integer>selectCase()
                            .when(cb.equal(title, term), 0)
                            .when(cb.like(title, prefix, '\\'), 1)
                            .when(cb.like(author, pattern, '\\'), 2)
                            .when(cb.like(subjectField, pattern, '\\'), 3)
                            .otherwise(4);
                    criteria.orderBy(cb.asc(relevance), cb.desc(root.get("id")));
                }
            }
            Predicate categoryFilter = category.isBlank() ? cb.conjunction()
                    : cb.equal(PersianSearchNormalizer.normalize(cb, root.get("subject")), category);
            if (term.isBlank() && pageable.getSort().isUnsorted()) {
                criteria.orderBy(cb.desc(root.get("id")));
            }
            return cb.and(active, search, categoryFilter);
        };
        return bookRepository.findAll(spec, pageable);
    }

    public List<PublicCategoryDto> publicCategories() {
        return bookRepository.countActiveSubjects().stream()
                .map(row -> new PublicCategoryDto(row.getSubject(), row.getTitleCount()))
                .toList();
    }

    /** Backward-compatible create without an explicit Work link. */
    public Book createBook(Book book, MultipartFile bookCoverFile) throws IOException {
        return createBook(book, bookCoverFile, null);
    }

    /**
     * Creates a book (an Edition in the Work/Edition/Item model) and attaches it to a Work.
     *
     * <p>When {@code workId} is null the transient {@code workId} hint on the payload is used;
     * if that is also null a Work is created from the book metadata, mirroring
     * {@link #updateBook(Long, Book, MultipartFile, Long, boolean)} so every new record is
     * reachable from the Work model instead of leaving orphan editions.
     */
    public Book createBook(Book book, MultipartFile bookCoverFile, Long workId) throws IOException {
        // Never trust a client-supplied identity on create: a set id turns save() into
        // a merge that can overwrite an existing row (mass assignment). The id and the
        // back-reference collection are always server-controlled.
        book.setId(null);
        book.setLoans(null);
        normalizeBookIsbns(book);
        ensureIsbnUnique(book, null);
        // A book created without an explicit flag is an ACTIVE book. A null flag used to be
        // persisted verbatim, which made the record invisible to ?active=true listings,
        // uncounted on the dashboard and impossible to lend or reserve (the business guards
        // treat any non-true flag as inactive). PersonService already forces the same default
        // for members, so this restores symmetry between the two create paths.
        if (book.getActive() == null) {
            book.setActive(true);
        }
        if (bookCoverFile != null && !bookCoverFile.isEmpty()) {
            book.setBookCoverFile(bookCoverFile.getBytes());
        }
        Long resolvedWorkId = workId != null ? workId : book.getWorkId();
        if (resolvedWorkId != null) {
            attachWork(book, resolvedWorkId, false);
        } else if (book.getWork() == null) {
            // Every edition belongs to a work: create one from the metadata when the caller
            // did not pick an existing work, matching the update path.
            attachWork(book, null, true);
        }
        return bookRepository.save(book);
    }

    public Book updateBook(Long id, Book bookDetails, MultipartFile bookCoverFile) throws IOException {
        return updateBook(id, bookDetails, bookCoverFile, null, false);
    }

    public Book updateBook(Long id, Book bookDetails, MultipartFile bookCoverFile, Long workId, boolean workIdProvided) throws IOException {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Book not found with id " + id));

        book.setTitle(bookDetails.getTitle());
        book.setAuthor(bookDetails.getAuthor());
        book.setTranslator(bookDetails.getTranslator());
        book.setPublisher(bookDetails.getPublisher());
        book.setIsbn10(bookDetails.getIsbn10());
        book.setIsbn13(bookDetails.getIsbn13());
        normalizeBookIsbns(book);
        ensureIsbnUnique(book, id);
        book.setDescription(bookDetails.getDescription()); // اضافه شده
        book.setDeweyDecimal(bookDetails.getDeweyDecimal());
        book.setCongressClassification(bookDetails.getCongressClassification());
        book.setSubject(bookDetails.getSubject());
        book.setSummary(bookDetails.getSummary());
        book.setPublicationDate(bookDetails.getPublicationDate());
        book.setPageCount(bookDetails.getPageCount());
        book.setLanguage(bookDetails.getLanguage());
        book.setEdition(bookDetails.getEdition());
        book.setCopyCount(bookDetails.getCopyCount()); // اضافه شده
        book.setLibrarySection(bookDetails.getLibrarySection()); // اضافه شده
        book.setShelfCode(bookDetails.getShelfCode()); // اضافه شده
        book.setRowNumbers(bookDetails.getRowNumbers()); // اضافه شده
        book.setColumnNumber(bookDetails.getColumnNumber()); // اضافه شده
        book.setPositionNote(bookDetails.getPositionNote()); // اضافه شده
        // Only an explicit flag changes the state: a null means "the client did not send it",
        // and overwriting the row with null would silently make the book unloanable and
        // invisible. `false` still deactivates explicitly.
        if (bookDetails.getActive() != null) {
            book.setActive(bookDetails.getActive());
        }

        if (bookCoverFile != null && !bookCoverFile.isEmpty()) {
            book.setBookCoverFile(bookCoverFile.getBytes());
        } else if (bookDetails.getBookCoverFile() == null) { // اگر bookCoverFile null فرستاده شده بود و فایل جدیدی هم نبود، یعنی حذف جلد
            book.setBookCoverFile(null);
        }
        // اگر bookDetails.getBookCoverFile() مقداری داشت و فایل جدیدی هم آپلود نشده بود، جلد قبلی باقی می‌ماند

        if (workIdProvided) {
            attachWork(book, workId, false);
        } else if (book.getWork() == null) {
            // Keep existing records/model consistent: an edited legacy book with no work gets one.
            attachWork(book, null, true);
        }
        return bookRepository.save(book);
    }

    /**
     * Soft-deletes a book by flipping its {@code active} flag.
     *
     * <p>A hard delete was destructive here: {@link Book#getLoans()} is mapped with
     * {@code cascade = ALL, orphanRemoval = true}, so removing the book also removed its
     * entire loan history (the library audit trail) and could fail with an FK violation
     * when loans referenced it. The {@code active} flag already exists and is honoured by
     * {@link ir.iau.library.specification.BookSpecification}, so deactivation preserves
     * history while hiding the book from active listings.
     */
    public void deleteBookById(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Book not found with id " + id));
        // Soft delete: keep the row (and therefore the loan/reservation history) and only
        // hide the book from active listings. Deleting the row cascaded into its loans via
        // orphanRemoval and failed outright when a reservation referenced it.
        book.setActive(false);
        bookRepository.save(book);
    }

    public Book restoreBook(Long id) {
        Book book = bookRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Book not found with id " + id));
        book.setActive(true);
        return bookRepository.save(book);
    }

    public Optional<Book> getBookById(Long id) {
        // Include inactive books so operators can still inspect and edit deactivated records.
        return bookRepository.findById(id);
    }

    /**
     * Reads the stored cover image inside the service transaction, so the blob is initialised
     * while the persistence context is still open (a detached entity must never be asked for
     * its lazy blob from the controller).
     *
     * @return the image bytes, or empty when the book has no cover
     */
    public Optional<byte[]> getCoverImage(Long id) {
        return bookRepository.findById(id)
                .map(Book::getBookCoverFile)
                .filter(bytes -> bytes != null && bytes.length > 0);
    }

    /** Canonicalize identifiers on every catalog write so search, deduplication and scanner paths agree. */
    public static void normalizeBookIsbns(Book book) {
        String isbn10 = Isbn.normalize(book.getIsbn10());
        String isbn13 = Isbn.normalize(book.getIsbn13());
        if (!isbn10.isEmpty() && !Isbn.isValid(isbn10)) {
            throw new IllegalArgumentException("شابک ۱۰ رقمی معتبر نیست");
        }
        if (!isbn13.isEmpty() && !Isbn.isValid(isbn13)) {
            throw new IllegalArgumentException("شابک ۱۳ رقمی معتبر نیست");
        }
        book.setIsbn10(isbn10.isEmpty() ? null : isbn10);
        book.setIsbn13(isbn13.isEmpty() ? null : isbn13);
    }

    private void ensureIsbnUnique(Book book, Long excludeId) {
        if (book.getIsbn10() != null) {
            boolean exists = bookRepository.findByIsbn10In(java.util.List.of(book.getIsbn10())).stream()
                    .anyMatch(b -> excludeId == null || !excludeId.equals(b.getId()));
            if (exists) {
                throw new IllegalStateException("Another book already uses ISBN-10 " + book.getIsbn10());
            }
        }
        if (book.getIsbn13() != null) {
            boolean exists = bookRepository.findByIsbn13In(java.util.List.of(book.getIsbn13())).stream()
                    .anyMatch(b -> excludeId == null || !excludeId.equals(b.getId()));
            if (exists) {
                throw new IllegalStateException("Another book already uses ISBN-13 " + book.getIsbn13());
            }
        }
    }

    /**
     * Attaches a Work (intellectual work) to the given Book (edition/manifestation).
     * When {@code workId} is provided, it must exist. When {@code workId} is null and
     * {@code createIfMissing} is true, a Work is auto-created from the book's metadata
     * so every edition participates in the Work/Edition/Item model deterministically.
     */
    public void attachWork(Book book, Long workId, boolean createIfMissing) {
        if (workId != null) {
            if (workRepository == null) {
                throw new EntityNotFoundException("Work repository is not available");
            }
            Work work = workRepository.findById(workId)
                    .orElseThrow(() -> new EntityNotFoundException("Work not found with id " + workId));
            book.setWork(work);
            return;
        }
        if (!createIfMissing) {
            book.setWork(null);
            return;
        }
        if (workRepository == null) {
            return; // defensive for lightweight unit tests without Spring context
        }
        Work work = newWorkFromBook(book);
        Work saved = workRepository.save(work);
        book.setWork(saved != null ? saved : work);
    }

    public Work newWorkFromBook(Book book) {
        String title = book.getTitle() == null ? "Untitled work" : book.getTitle().trim();
        if (title.isEmpty()) title = "Untitled work";
        if (title.length() > 255) title = title.substring(0, 255);
        Instant now = Instant.now();
        return Work.builder()
                .title(title)
                .normalizedTitle(normalizeWorkTitle(title))
                .description(truncate(book.getDescription(), 2000))
                .subject(truncate(book.getSubject(), 255))
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        String t = value.trim();
        if (t.isEmpty()) return null;
        return t.length() <= max ? t : t.substring(0, max);
    }

    public static String normalizeWorkTitle(String title) {
        if (title == null) return "";
        return title.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /** Explicit link/unlink endpoint support. */
    public Book linkWork(Long bookId, Long workId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new EntityNotFoundException("Book not found with id " + bookId));
        attachWork(book, workId, false);
        return bookRepository.save(book);
    }
}
