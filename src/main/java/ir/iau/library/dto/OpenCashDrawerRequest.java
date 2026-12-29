package ir.iau.library.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record OpenCashDrawerRequest(
        @NotNull @PositiveOrZero Integer openingAmount,
        @Size(max = 500) String note) {
}
