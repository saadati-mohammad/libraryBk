package ir.iau.library.service;

import ir.iau.library.dto.FineLedgerEntryDto;
import ir.iau.library.entity.Fine;
import ir.iau.library.entity.FineLedgerEntry;
import ir.iau.library.repository.FineLedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FineLedgerService {
    private final FineLedgerEntryRepository repo;

    @Transactional
    public FineLedgerEntry append(Fine fine, String type, int amount, Integer balanceAfter,
                                  String note, String actor, Long reversesEntryId) {
        String safeNote = note == null ? null : note.substring(0, Math.min(note.length(), 500));
        String safeActor = actor == null ? null : actor.substring(0, Math.min(actor.length(), 254));
        FineLedgerEntry entry = FineLedgerEntry.builder()
                .fine(fine)
                .entryType(type)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .note(safeNote)
                .createdBy(safeActor)
                .createdAt(Instant.now())
                .reversesEntryId(reversesEntryId)
                .build();
        return repo.save(entry);
    }

    @Transactional(readOnly = true)
    public List<FineLedgerEntryDto> forFine(Long fineId) {
        return repo.findByFineIdOrderByCreatedAtAsc(fineId).stream()
                .map(FineLedgerEntryDto::from)
                .toList();
    }
}
