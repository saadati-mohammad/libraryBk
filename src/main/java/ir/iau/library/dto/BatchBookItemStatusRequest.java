package ir.iau.library.dto;

import ir.iau.library.entity.BookItemStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BatchBookItemStatusRequest(
        @NotEmpty @Size(max = 50) List<@NotNull Long> ids,
        @NotNull BookItemStatus status) {
}
