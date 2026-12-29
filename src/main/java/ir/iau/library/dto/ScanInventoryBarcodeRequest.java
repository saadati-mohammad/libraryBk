package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ScanInventoryBarcodeRequest(
        @NotBlank @Size(max = 120) String barcode) {
}
