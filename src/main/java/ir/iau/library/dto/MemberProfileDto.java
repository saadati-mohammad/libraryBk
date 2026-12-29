package ir.iau.library.dto;

import ir.iau.library.entity.MembershipPlan;
import ir.iau.library.entity.Person;

import java.time.LocalDate;

/** Self-service profile view; omits national identifier, address, notes, and credentials. */
public record MemberProfileDto(Long id, String firstName, String lastName, String email,
                               String phone, LocalDate membershipDate, String membershipType,
                               boolean active, String membershipPlanCode, String membershipPlanName,
                               Integer loanDays, Integer maxLoans, Integer maxRenewals,
                               Integer maxReservations, Integer finePerDay) {
    public static MemberProfileDto from(Person person) {
        MembershipPlan plan = person.getMembershipPlan();
        return new MemberProfileDto(person.getId(), person.getFirstName(), person.getLastName(),
                person.getEmail(), person.getPhone(), person.getMembershipDate(),
                person.getMembershipType(), Boolean.TRUE.equals(person.getActive()),
                plan == null ? null : plan.getCode(),
                plan == null ? null : plan.getName(),
                plan == null ? null : plan.getLoanDays(),
                plan == null ? null : plan.getMaxLoans(),
                plan == null ? null : plan.getMaxRenewals(),
                plan == null ? null : plan.getMaxReservations(),
                plan == null ? null : plan.getFinePerDay());
    }
}
