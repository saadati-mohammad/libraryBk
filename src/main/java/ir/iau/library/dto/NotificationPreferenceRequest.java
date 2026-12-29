package ir.iau.library.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record NotificationPreferenceRequest(
        @NotNull Boolean emailEnabled,
        @NotNull Boolean smsEnabled,
        @NotNull Boolean pushEnabled,
        @Pattern(regexp = "^(?:[01]\\d|2[0-3]):[0-5]\\d$") String quietHoursStart,
        @Pattern(regexp = "^(?:[01]\\d|2[0-3]):[0-5]\\d$") String quietHoursEnd) {
}
