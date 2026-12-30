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
        Long paymentId,
        Long reversedByEntryId) {

    public static FineLedgerEntryDto from(FineLedgerEntry entry) {
        return from(entry, null);
    }

    public static FineLedgerEntryDto from(FineLedgerEntry entry, Long reversedByEntryId) {
        return new FineLedgerEntryDto(
                entry.getId(), entry.getEntryType(), entry.getAmount(), entry.getBalanceAfter(),
                entry.getNote(), entry.getCreatedAt(), entry.getCreatedBy(), entry.getReversesEntryId(),
                entry.getPayment() == null ? null : entry.getPayment().getId(), reversedByEntryId);
    }
}
