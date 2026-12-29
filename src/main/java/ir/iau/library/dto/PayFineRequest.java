package ir.iau.library.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PayFineRequest(
        @Positive Integer amount,
        @Size(max = 32) String method,
        @Size(max = 120) String referenceCode,
        @Size(max = 1000) String note) {
}
