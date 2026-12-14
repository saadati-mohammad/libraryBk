package ir.iau.library.dto;

import ir.iau.library.entity.MembershipPlan;
import java.time.Instant;

public record MembershipPlanDto(
        Long id,
        String code,
        String name,
        String description,
        Integer loanDays,
        Integer maxLoans,
        Integer maxRenewals,
        Integer maxReservations,
        Integer finePerDay,
        Boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static MembershipPlanDto from(MembershipPlan p) {
        return new MembershipPlanDto(p.getId(), p.getCode(), p.getName(), p.getDescription(),
                p.getLoanDays(), p.getMaxLoans(), p.getMaxRenewals(), p.getMaxReservations(),
                p.getFinePerDay(), p.getActive(), p.getCreatedAt(), p.getUpdatedAt());
    }

    public MembershipPlan toEntity() {
        return MembershipPlan.builder()
                .id(id)
                .code(code)
                .name(name)
                .description(description)
                .loanDays(loanDays)
                .maxLoans(maxLoans)
                .maxRenewals(maxRenewals)
                .maxReservations(maxReservations)
                .finePerDay(finePerDay)
                .active(active)
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
    }
}
