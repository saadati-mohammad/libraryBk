package ir.iau.library.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateFineRequest(
        @NotNull @Positive Long personId,
        @Positive Long loanId,
        @NotNull @Positive Integer amount,
        @Size(max = 255) String reason,
        @Size(max = 1000) String note) {
}
