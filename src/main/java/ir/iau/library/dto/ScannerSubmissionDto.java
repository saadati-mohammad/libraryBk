package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record ScannerSubmissionDto(
        @NotBlank @Size(max = 128) String pairingToken,
        @NotBlank @Size(max = 24) String barcode,
        Long deviceId,
        @Size(max = 128) String deviceToken,
        @Pattern(regexp = "(?i)^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$") String submissionId) { }
