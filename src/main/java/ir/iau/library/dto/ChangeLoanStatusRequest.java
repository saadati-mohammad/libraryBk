package ir.iau.library.dto;

import ir.iau.library.entity.LoanStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeLoanStatusRequest(
        @NotNull LoanStatus status,
        @NotBlank @Size(max = 500) String reason) {
}
