package ir.iau.library.dto;

import ir.iau.library.entity.FineLedgerEntry;

import java.time.Instant;

public record FineLedgerEntryDto(
        Long id,
        String entryType,
        Integer amount,
        Integer balanceAfter,
        String note,
        Instant createdAt,
        String createdBy,
        Long reversesEntryId,
        Long paymentId) {

    public static FineLedgerEntryDto from(FineLedgerEntry entry) {
        return new FineLedgerEntryDto(
                entry.getId(),
                entry.getEntryType(),
                entry.getAmount(),
                entry.getBalanceAfter(),
                entry.getNote(),
                entry.getCreatedAt(),
                entry.getCreatedBy(),
                entry.getReversesEntryId(),
                entry.getPayment() == null ? null : entry.getPayment().getId());
    }
}
