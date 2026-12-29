package ir.iau.library.controller;

import ir.iau.library.dto.CloseCashDrawerRequest;
import ir.iau.library.dto.OpenCashDrawerRequest;
import ir.iau.library.entity.CashDrawerSession;
import ir.iau.library.repository.AppSettingRepository;
import ir.iau.library.repository.CashDrawerSessionRepository;
import ir.iau.library.service.AuditEventService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/cash-fund")
@RequiredArgsConstructor
public class CashFundController {
    private static final String OPEN_SESSION_LOCK_KEY = "system.cash_drawer_open_lock";
    private final CashDrawerSessionRepository repo;
    private final AppSettingRepository appSettings;
    private final AuditEventService auditEventService;

    @GetMapping
    @Transactional(readOnly = true)
    public List<CashDrawerSession> list() {
        return repo.findAll();
    }

    @PostMapping("/open")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public CashDrawerSession open(@Valid @RequestBody OpenCashDrawerRequest body,
                                  Authentication authentication) {
        // A pre-seeded singleton setting row serializes the empty-table case as well as
        // existing sessions, including requests handled by different application instances.
        appSettings.findBySettingKeyForUpdate(OPEN_SESSION_LOCK_KEY)
                .orElseThrow(() -> new IllegalStateException("Cash drawer lock is not initialized"));
        if (repo.findFirstByClosedAtIsNullOrderByOpenedAtDesc().isPresent()) {
            throw new IllegalStateException("A cash drawer session is already open");
        }
        CashDrawerSession session = repo.save(CashDrawerSession.builder()
                .openedBy(authentication.getName())
                .openedAt(Instant.now())
                .openingAmount(body.openingAmount())
                .note(body.note())
                .build());
        auditEventService.record(authentication.getName(), "CASH_DRAWER_OPENED",
                "CashDrawerSession", String.valueOf(session.getId()),
                Map.of("openingAmount", body.openingAmount()));
        return session;
    }

    @PostMapping("/{id}/close")
    @Transactional
    public CashDrawerSession close(@PathVariable Long id,
                                   @Valid @RequestBody CloseCashDrawerRequest body,
                                   Authentication authentication) {
        CashDrawerSession session = repo.findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Cash drawer session not found"));
        if (session.getClosedAt() != null) {
            throw new IllegalStateException("Cash drawer session is already closed");
        }
        session.setClosedBy(authentication.getName());
        session.setClosedAt(Instant.now());
        session.setClosingAmount(body.closingAmount());
        CashDrawerSession saved = repo.save(session);
        auditEventService.record(authentication.getName(), "CASH_DRAWER_CLOSED",
                "CashDrawerSession", String.valueOf(saved.getId()),
                Map.of("openingAmount", saved.getOpeningAmount(),
                        "closingAmount", saved.getClosingAmount()));
        return saved;
    }
}
