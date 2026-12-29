package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateInventorySessionRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 120) String locationCode) {
}
