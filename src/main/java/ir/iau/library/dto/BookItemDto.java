package ir.iau.library.dto;

import ir.iau.library.entity.BookItem;

import java.time.Instant;

public record BookItemDto(Long id, Long bookId, String bookTitle, Long workId, String workTitle,
                          String barcode, String status,
                          String locationCode, String conditionNote, Boolean active,
                          Instant createdAt, Instant updatedAt) {
    public static BookItemDto from(BookItem item) {
        Long workId = null;
        String workTitle = null;
        try {
            if (item.getBook() != null && item.getBook().getWork() != null) {
                workId = item.getBook().getWork().getId();
                workTitle = item.getBook().getWork().getTitle();
            }
        } catch (Exception ignored) { /* defensive */ }
        return new BookItemDto(item.getId(),
                item.getBook().getId(),
                item.getBook().getTitle(),
                workId,
                workTitle,
                item.getBarcode(),
                item.getStatus().name(),
                item.getLocationCode(),
                item.getConditionNote(),
                item.getActive(),
                item.getCreatedAt(),
                item.getUpdatedAt());
    }
}
