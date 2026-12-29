package ir.iau.library.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

/**
 * Read-model for {@code Person}.
 *
 * <p>Mirrors every non-blob field of the entity so the existing JSON contract is
 * preserved, but deliberately omits {@code profilePicture} (a {@code LONGBLOB}).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PersonDto {
    private Long id;
    @NotBlank(message = "نام الزامی است")
    @Size(max = 255)
    private String firstName;
    @NotBlank(message = "نام خانوادگی الزامی است")
    @Size(max = 255)
    private String lastName;
    @NotBlank(message = "ایمیل الزامی است")
    @jakarta.validation.constraints.Email(message = "قالب ایمیل نامعتبر است")
    private String email;
    @NotBlank(message = "کد ملی الزامی است")
    private String nationalId;
    private String phone;
    private LocalDate birthDate;
    private LocalDate membershipDate;
    private String membershipType;
    private String address;
    private String notes;
    private Boolean active;
    /**
     * True when the member has a stored profile picture. The bytes are served by
     * {@code GET /api/person/{id}/picture}; the flag keeps image payloads out of list responses.
     */
    private Boolean hasPicture;
    private Long membershipPlanId;
    private String membershipPlanCode;
    private String membershipPlanName;
    /** True when a request explicitly submits a plan assignment or clear operation. */
    private Boolean membershipPlanSpecified;
}
