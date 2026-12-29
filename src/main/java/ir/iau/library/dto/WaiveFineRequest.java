package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record WaiveFineRequest(
        @NotBlank @Size(max = 500) String reason) {
}
