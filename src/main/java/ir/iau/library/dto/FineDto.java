package ir.iau.library.dto;

import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineStatus;

import java.time.Instant;

public record FineDto(Long id, Long personId, String personName, Long loanId, Integer amount,
                      Integer paidAmount, Integer outstandingAmount,
                      String currency, String reason, String status, Instant createdAt,
                      Instant paidAt, Instant waivedAt, String waivedReason, String note,
                      Integer waivedAmount) {
    public static FineDto from(Fine fine) {
        String name = fine.getPerson().getFirstName() + " " + fine.getPerson().getLastName();
        int paid = fine.getPaidAmount() == null ? 0 : fine.getPaidAmount();
        int total = fine.getAmount() == null ? 0 : fine.getAmount();
        int remaining = Math.max(0, total - paid);
        boolean waived = fine.getStatus() == FineStatus.WAIVED;
        return new FineDto(fine.getId(), fine.getPerson().getId(), name,
                fine.getLoan() == null ? null : fine.getLoan().getId(),
                fine.getAmount(), paid, waived ? 0 : remaining,
                fine.getCurrency(), fine.getReason(), fine.getStatus().name(),
                fine.getCreatedAt(), fine.getPaidAt(), fine.getWaivedAt(), fine.getWaivedReason(),
                fine.getNote(), waived ? remaining : 0);
    }
}
