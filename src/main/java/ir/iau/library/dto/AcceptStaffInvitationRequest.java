package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AcceptStaffInvitationRequest(
        @NotBlank @Size(min = 32, max = 200) String token,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._@+-]{2,79}") String username,
        @NotBlank @Size(max = 160) String displayName,
        @NotBlank @Size(min = 12, max = 128) String password) { }
