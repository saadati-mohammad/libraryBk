package ir.iau.library.dto;

import ir.iau.library.entity.BookItemStatus;
import jakarta.validation.constraints.Size;

public record UpdateBookItemRequest(
        BookItemStatus status,
        @Size(max = 1000) String conditionNote) {
}
