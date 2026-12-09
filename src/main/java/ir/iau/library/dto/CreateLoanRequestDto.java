package ir.iau.library.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateLoanRequestDto {

    @NotNull(message = "personId is required")
    private Long personId;

    @NotNull(message = "bookId is required")
    private Long bookId;

    @Size(max = 1000, message = "notes must be at most 1000 characters")
    private String notes;

    /** Optional: bind loan to a specific physical copy. */
    private Long bookItemId;

    /** Optional alternative to bookItemId. */
    @Size(max = 64, message = "bookItemBarcode must be at most 64 characters")
    private String bookItemBarcode;
}
