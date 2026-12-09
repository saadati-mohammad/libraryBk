package ir.iau.library.dto;

import ir.iau.library.entity.BookItem;

import java.time.Instant;

public record BookItemDto(Long id, Long bookId, String bookTitle, String barcode, String status,
                          String locationCode, String conditionNote, Boolean active,
                          Instant createdAt, Instant updatedAt) {
    public static BookItemDto from(BookItem item) {
        return new BookItemDto(item.getId(), item.getBook().getId(), item.getBook().getTitle(),
                item.getBarcode(), item.getStatus().name(), item.getLocationCode(),
                item.getConditionNote(), item.getActive(), item.getCreatedAt(), item.getUpdatedAt());
    }
}
