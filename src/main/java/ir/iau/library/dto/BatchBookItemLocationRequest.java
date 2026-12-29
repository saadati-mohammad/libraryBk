package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BatchBookItemLocationRequest(
        @NotEmpty @Size(max = 50) List<@NotNull Long> ids,
        @NotBlank @Size(max = 120) String locationCode) {
}
