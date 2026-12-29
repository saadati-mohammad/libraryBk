package ir.iau.library.controller;

import ir.iau.library.dto.FineLedgerEntryDto;
import ir.iau.library.service.FineLedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fines")
@RequiredArgsConstructor
public class FineLedgerController {
    private final FineLedgerService ledgerService;

    @GetMapping("/{id}/ledger")
    public List<FineLedgerEntryDto> ledger(@PathVariable Long id) {
        return ledgerService.forFine(id);
    }
}
