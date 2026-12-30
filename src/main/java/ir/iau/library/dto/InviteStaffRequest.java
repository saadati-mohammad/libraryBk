package ir.iau.library.dto;

import ir.iau.library.entity.StaffRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InviteStaffRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull StaffRole role) { }
