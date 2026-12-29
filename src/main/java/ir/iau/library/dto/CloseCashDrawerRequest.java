package ir.iau.library.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record CloseCashDrawerRequest(
        @NotNull @PositiveOrZero Integer closingAmount) {
}
