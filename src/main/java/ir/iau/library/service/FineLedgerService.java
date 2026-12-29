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
        FineLedgerEntry entry = FineLedgerEntry.builder()
                .fine(fine)
                .entryType(type)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .note(note)
                .createdBy(actor)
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
