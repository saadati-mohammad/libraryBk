package ir.iau.library.dto;

import ir.iau.library.entity.Book;

import java.time.LocalDate;

/** Public catalog projection. Internal shelf locations and staff notes are excluded. */
public record PublicBookDto(
        Long id,
        String title,
        String author,
        String publisher,
        String isbn13,
        String summary,
        String description,
        String subject,
        LocalDate publicationDate,
        Integer pageCount,
        String language,
        String edition,
        Integer copyCount,
        boolean hasCover,
        Long workId,
        String workTitle) {

    public static PublicBookDto from(Book book) {
        Long workId = null;
        String workTitle = null;
        try {
            if (book.getWork() != null) {
                workId = book.getWork().getId();
                workTitle = book.getWork().getTitle();
            }
        } catch (Exception ignored) { /* lazy proxy outside tx */ }
        return new PublicBookDto(book.getId(), book.getTitle(), book.getAuthor(), book.getPublisher(),
                book.getIsbn13(), book.getSummary(), book.getDescription(), book.getSubject(),
                book.getPublicationDate(), book.getPageCount(), book.getLanguage(), book.getEdition(),
                book.getCopyCount(), book.getBookCoverFile() != null && book.getBookCoverFile().length > 0,
                workId, workTitle);
    }
}
