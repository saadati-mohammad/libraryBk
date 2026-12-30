package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommitImportPreviewRequest(
        @NotBlank @Size(max = 36) String previewToken) {
}
