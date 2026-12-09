package ir.iau.library.dto;

import ir.iau.library.entity.Payment;

import java.time.Instant;

public record PaymentDto(Long id, Long personId, Long fineId, Integer amount, String currency,
                         String method, String referenceCode, String note, Instant createdAt, String createdBy) {
    public static PaymentDto from(Payment p) {
        return new PaymentDto(p.getId(), p.getPerson().getId(), p.getFine() == null ? null : p.getFine().getId(),
                p.getAmount(), p.getCurrency(), p.getMethod(), p.getReferenceCode(), p.getNote(),
                p.getCreatedAt(), p.getCreatedBy());
    }
}
