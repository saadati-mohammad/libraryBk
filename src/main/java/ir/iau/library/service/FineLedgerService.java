package ir.iau.library.service;

import ir.iau.library.dto.FineLedgerEntryDto;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineLedgerEntry;
import ir.iau.library.entity.FineStatus;
import ir.iau.library.entity.Payment;
import ir.iau.library.repository.FineLedgerEntryRepository;
import ir.iau.library.repository.FineRepository;
import ir.iau.library.repository.PaymentRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FineLedgerService {
    private final FineLedgerEntryRepository repo;
    private final FineRepository fines;
    private final PaymentRepository payments;
    private final AuditEventService auditEventService;

    @Transactional
    public FineLedgerEntry append(Fine fine, String type, int amount, Integer balanceAfter,
                                  String note, String actor, Long reversesEntryId) {
        return persist(fine, type, amount, balanceAfter, note, actor, reversesEntryId,
                null, null, null);
    }

    @Transactional
    public FineLedgerEntry appendPayment(Fine fine, Payment payment, int amount, Integer balanceAfter,
                                         String note, String actor) {
        if (payment == null || payment.getId() == null) {
            throw new IllegalArgumentException("A persisted payment is required for a payment ledger entry");
        }
        return persist(fine, "PAYMENT", amount, balanceAfter, note, actor, null,
                payment, "payment:" + payment.getId(), null);
    }

    private FineLedgerEntry persist(Fine fine, String type, int amount, Integer balanceAfter,
                                    String note, String actor, Long reversesEntryId,
                                    Payment payment, String sourceKey, Instant createdAt) {
        String safeNote = note == null ? null : note.substring(0, Math.min(note.length(), 500));
        String safeActor = actor == null ? null : actor.substring(0, Math.min(actor.length(), 254));
        FineLedgerEntry entry = FineLedgerEntry.builder()
                .fine(fine)
                .entryType(type)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .note(safeNote)
                .createdBy(safeActor)
                .createdAt(createdAt == null ? Instant.now() : createdAt)
                .reversesEntryId(reversesEntryId)
                .payment(payment)
                .sourceKey(sourceKey)
                .build();
        return repo.save(entry);
    }

    @Transactional(readOnly = true)
    public FineLedgerEntryDto getEntry(Long entryId) {
        FineLedgerEntry entry = repo.findById(entryId)
                .orElseThrow(() -> new EntityNotFoundException("Ledger entry not found"));
        return FineLedgerEntryDto.from(entry);
    }

    @Transactional(readOnly = true)
    public List<FineLedgerEntryDto> forFine(Long fineId) {
        if (!fines.existsById(fineId)) throw new EntityNotFoundException("Fine not found");
        List<FineLedgerEntry> entries = repo.findByFineIdOrderByCreatedAtAsc(fineId);
        Map<Long, Long> reversedBy = entries.stream()
                .filter(entry -> entry.getReversesEntryId() != null)
                .collect(java.util.stream.Collectors.toMap(
                        FineLedgerEntry::getReversesEntryId, FineLedgerEntry::getId));
        return entries.stream()
                .map(entry -> FineLedgerEntryDto.from(entry, reversedBy.get(entry.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public BackfillResult previewLegacyBackfill(int requestedLimit) {
        return previewLegacyBackfill(0, requestedLimit);
    }

    @Transactional(readOnly = true)
    public BackfillResult previewLegacyBackfill(int requestedPage, int requestedLimit) {
        int limit = normalizeLimit(requestedLimit);
        int pageNumber = normalizePage(requestedPage);
        var page = fines.findAllByOrderByCreatedAtDesc(PageRequest.of(pageNumber, limit,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        int existing = 0;
        int eligible = 0;
        int review = 0;
        for (Fine fine : page.getContent()) {
            if (repo.existsByFineId(fine.getId())) {
                existing++;
            } else if (isLegacyLedgerConsistent(fine, payments.findByFineIdOrderByCreatedAtAsc(fine.getId()))) {
                eligible++;
            } else {
                review++;
            }
        }
        return new BackfillResult(pageNumber, page.getNumberOfElements(), eligible, 0, existing, review,
                page.hasNext(), limit);
    }

    @Transactional
    public BackfillResult backfillLegacy(int requestedLimit, String actor) {
        return backfillLegacy(0, requestedLimit, actor);
    }

    @Transactional
    public BackfillResult backfillLegacy(int requestedPage, int requestedLimit, String actor) {
        int limit = normalizeLimit(requestedLimit);
        int pageNumber = normalizePage(requestedPage);
        var page = fines.findAllByOrderByCreatedAtDesc(PageRequest.of(pageNumber, limit,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        int existing = 0;
        int imported = 0;
        int review = 0;
        for (Fine reference : page.getContent()) {
            Fine fine = fines.findByIdForUpdate(reference.getId())
                    .orElseThrow(() -> new EntityNotFoundException("Fine not found: " + reference.getId()));
            // The row lock serializes parallel backfill requests; this second check makes
            // repeat submissions and retries harmless.
            if (repo.existsByFineId(fine.getId())) {
                existing++;
                continue;
            }
            List<Payment> legacyPayments = payments.findByFineIdOrderByCreatedAtAsc(fine.getId());
            if (!isLegacyLedgerConsistent(fine, legacyPayments)) {
                review++;
                continue;
            }

            int amount = fine.getAmount();
            int paid = fine.getPaidAmount() == null ? 0 : fine.getPaidAmount();
            int balance = amount;
            persist(fine, "CHARGE", amount, amount - paid, "Legacy opening charge imported",
                    actor, null, null, "legacy:fine:" + fine.getId() + ":charge", fine.getCreatedAt());

            for (Payment payment : legacyPayments) {
                int paymentAmount = payment.getAmount();
                balance -= paymentAmount;
                persist(fine, "PAYMENT", -paymentAmount, Math.max(0, balance),
                        "Legacy payment #" + payment.getId(), payment.getCreatedBy(),
                        null, payment, "legacy:payment:" + payment.getId(), payment.getCreatedAt());
            }

            if (fine.getStatus() == FineStatus.WAIVED) {
                int waived = amount - paid;
                persist(fine, "WAIVER", -waived, 0,
                        fine.getWaivedReason() == null ? "Legacy waiver imported" : fine.getWaivedReason(),
                        actor, null, null, "legacy:fine:" + fine.getId() + ":waiver",
                        fine.getWaivedAt());
            }
            imported++;
        }

        Map<String, Object> detail = new HashMap<>();
        detail.put("page", pageNumber);
        detail.put("scanned", page.getNumberOfElements());
        detail.put("imported", imported);
        detail.put("alreadyHadLedger", existing);
        detail.put("requiresManualReview", review);
        detail.put("limit", limit);
        auditEventService.record(actor, "FINE_LEDGER_LEGACY_BACKFILL", "FineLedger", "batch", detail);
        return new BackfillResult(pageNumber, page.getNumberOfElements(), 0, imported, existing,
                review, page.hasNext(), limit);
    }

    @Transactional
    public FineLedgerEntryDto adjust(Long fineId, int delta, String reason, String actor) {
        if (delta == 0) throw new IllegalArgumentException("Adjustment must not be zero");
        requireReason(reason);
        Fine fine = fines.findByIdForUpdate(fineId)
                .orElseThrow(() -> new EntityNotFoundException("Fine not found"));
        if (fine.getStatus() == FineStatus.WAIVED || fine.getStatus() == FineStatus.PAID) {
            throw new IllegalStateException("A paid or waived fine cannot be adjusted; reverse its ledger event first");
        }
        int paid = fine.getPaidAmount() == null ? 0 : fine.getPaidAmount();
        int updatedTotal;
        try {
            updatedTotal = Math.addExact(fine.getAmount(), delta);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Adjustment exceeds the supported amount range", e);
        }
        if (updatedTotal <= 0 || updatedTotal < paid) {
            throw new IllegalArgumentException("Adjustment cannot reduce the fine below the amount already paid");
        }
        fine.setAmount(updatedTotal);
        recalculateStatus(fine);
        Fine saved = fines.save(fine);
        FineLedgerEntry entry = append(saved, "ADJUSTMENT", delta, saved.outstandingAmount(),
                reason.trim(), actor, null);
        auditEventService.record(actor, "FINE_LEDGER_ADJUSTED", "Fine", String.valueOf(fineId),
                Map.of("ledgerEntryId", entry.getId(), "delta", delta, "reason", reason.trim()));
        return FineLedgerEntryDto.from(entry);
    }

    @Transactional
    public FineLedgerEntryDto reverse(Long fineId, Long entryId, String reason, String actor) {
        requireReason(reason);
        Fine fine = fines.findByIdForUpdate(fineId)
                .orElseThrow(() -> new EntityNotFoundException("Fine not found"));
        FineLedgerEntry original = repo.findByIdForUpdate(entryId)
                .orElseThrow(() -> new EntityNotFoundException("Ledger entry not found"));
        if (!fineId.equals(original.getFine().getId())) {
            throw new IllegalArgumentException("Ledger entry does not belong to this fine");
        }
        if ("REVERSAL".equals(original.getEntryType())) {
            throw new IllegalArgumentException("A reversal entry cannot itself be reversed");
        }
        if (repo.existsByReversesEntryId(entryId)) {
            throw new IllegalStateException("This ledger entry has already been reversed");
        }

        switch (original.getEntryType()) {
            case "PAYMENT" -> reversePayment(fine, original, reason, actor);
            case "WAIVER" -> reverseWaiver(fine);
            case "CHARGE", "ADJUSTMENT" -> reverseChargeOrAdjustment(fine, original);
            default -> throw new IllegalArgumentException("This ledger entry type cannot be reversed");
        }

        Fine saved = fines.save(fine);
        FineLedgerEntry reversal = persist(saved, "REVERSAL", -original.getAmount(),
                saved.outstandingAmount(), "Reversal of ledger entry #" + entryId + ": " + reason.trim(),
                actor, entryId, original.getPayment(), "reversal:" + entryId, null);
        auditEventService.record(actor, "FINE_LEDGER_ENTRY_REVERSED", "Fine", String.valueOf(fineId),
                Map.of("reversedEntryId", entryId, "reversalEntryId", reversal.getId(), "reason", reason.trim()));
        return FineLedgerEntryDto.from(reversal);
    }

    private void reversePayment(Fine fine, FineLedgerEntry original, String reason, String actor) {
        Payment reference = original.getPayment();
        if (reference == null || reference.getId() == null) {
            throw new IllegalStateException("This legacy payment has no source payment record and requires manual reconciliation");
        }
        Payment payment = payments.findByIdForUpdate(reference.getId())
                .orElseThrow(() -> new EntityNotFoundException("Payment not found"));
        if (payment.getReversedAt() != null) {
            throw new IllegalStateException("This payment has already been reversed");
        }
        if (fine.getStatus() == FineStatus.WAIVED) {
            throw new IllegalStateException("Reverse the waiver before reversing a payment");
        }
        int paid = fine.getPaidAmount() == null ? 0 : fine.getPaidAmount();
        int amount = payment.getAmount() == null ? 0 : payment.getAmount();
        if (amount <= 0 || amount > paid) {
            throw new IllegalStateException("The stored payment does not reconcile with the fine balance");
        }
        fine.setPaidAmount(paid - amount);
        fine.setPaidAt(null);
        recalculateStatus(fine);
        payment.setReversedAt(Instant.now());
        payment.setReversedBy(actor == null ? null : actor.substring(0, Math.min(actor.length(), 254)));
        payment.setReversalReason(reason.trim());
        payments.save(payment);
    }

    private static void reverseWaiver(Fine fine) {
        if (fine.getStatus() != FineStatus.WAIVED) {
            throw new IllegalStateException("The fine is no longer waived");
        }
        fine.setWaivedAt(null);
        fine.setWaivedReason(null);
        fine.setPaidAt(null);
        recalculateStatus(fine);
    }

    private static void reverseChargeOrAdjustment(Fine fine, FineLedgerEntry original) {
        if (fine.getStatus() == FineStatus.WAIVED) {
            throw new IllegalStateException("Reverse the waiver before changing its assessed amount");
        }
        int updatedTotal;
        try {
            updatedTotal = Math.subtractExact(fine.getAmount(), original.getAmount());
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Reversal exceeds the supported amount range", e);
        }
        int paid = fine.getPaidAmount() == null ? 0 : fine.getPaidAmount();
        if (updatedTotal <= 0 || updatedTotal < paid) {
            throw new IllegalStateException("Reversal would reduce the fine below the amount already paid");
        }
        fine.setAmount(updatedTotal);
        fine.setPaidAt(null);
        recalculateStatus(fine);
    }

    private static void recalculateStatus(Fine fine) {
        int total = fine.getAmount() == null ? 0 : fine.getAmount();
        int paid = fine.getPaidAmount() == null ? 0 : fine.getPaidAmount();
        if (paid >= total) {
            fine.setStatus(FineStatus.PAID);
            fine.setPaidAt(Instant.now());
        } else if (paid > 0) {
            fine.setStatus(FineStatus.PARTIALLY_PAID);
            fine.setPaidAt(null);
        } else {
            fine.setStatus(FineStatus.OUTSTANDING);
            fine.setPaidAt(null);
        }
    }

    private boolean isLegacyLedgerConsistent(Fine fine, List<Payment> legacyPayments) {
        if (fine.getAmount() == null || fine.getAmount() <= 0 || fine.getPaidAmount() == null
                || fine.getPaidAmount() < 0 || fine.getPaidAmount() > fine.getAmount()
                || fine.getStatus() == null) return false;
        long paymentTotal = 0;
        for (Payment payment : legacyPayments) {
            // A historical reversal has no original ledger provenance and cannot be
            // reconstructed safely from the current balance alone. Route it to review.
            if (payment.getAmount() == null || payment.getAmount() <= 0 || payment.getReversedAt() != null) {
                return false;
            }
            paymentTotal += payment.getAmount();
        }
        if (paymentTotal != fine.getPaidAmount()) return false;
        if (fine.getStatus() == FineStatus.WAIVED) {
            return fine.getAmount() > fine.getPaidAmount();
        }
        return (fine.getStatus() == FineStatus.PAID) == (fine.getPaidAmount().equals(fine.getAmount()));
    }

    private static int normalizeLimit(int requestedLimit) {
        return Math.min(Math.max(1, requestedLimit), 500);
    }

    private static int normalizePage(int requestedPage) {
        if (requestedPage < 0 || requestedPage > 100000) {
            throw new IllegalArgumentException("Backfill page must be between 0 and 100000");
        }
        return requestedPage;
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("A reason of 1 to 500 characters is required");
        }
    }

    public record BackfillResult(int page, int scanned, int eligible, int imported,
                                 int alreadyHadLedger, int requiresManualReview,
                                 boolean hasNext, int limit) {}
}
