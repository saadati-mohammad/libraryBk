package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateBookItemRequest(
        @NotNull @Positive Long bookId,
        @NotBlank @Size(max = 64) String barcode,
        @Size(max = 120) String locationCode,
        @Size(max = 1000) String conditionNote) {
}
