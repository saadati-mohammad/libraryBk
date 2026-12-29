package ir.iau.library.controller;

import ir.iau.library.entity.Person;
import ir.iau.library.repository.*;
import ir.iau.library.service.AuditEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/privacy")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PrivacyController {
    private final PersonRepository personRepository;
    private final BookLoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final MemberAccountRepository memberAccountRepository;
    private final AuditEventService auditEventService;

    @GetMapping("/export/{personId}")
    public Map<String, Object> export(@PathVariable Long personId) {
        Person person = personRepository.findById(personId)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Person not found"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("person", person);
        result.put("loans", loanRepository.findByPersonIdOrderByLoanDateDesc(personId));
        result.put("reservations", reservationRepository.findTop50ByPersonIdOrderByReservationDateDescIdDesc(personId));
        result.put("fines", fineRepository.findByPersonIdOrderByCreatedAtDesc(personId));
        return result;
    }

    @PostMapping("/anonymize/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void anonymize(@PathVariable Long personId, Authentication authentication) {
        Person person = personRepository.findById(personId)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Person not found"));

        // Disable the linked login and revoke every token issued before this operation.
        memberAccountRepository.findByPersonId(personId).ifPresent(account -> {
            account.setUsername("deactivated-" + personId + "@example.invalid");
            account.setAuthVersion(account.getAuthVersion() + 1);
        });

        person.setFirstName("deleted");
        person.setLastName("user");
        person.setEmail("deleted-" + personId + "@example.invalid");
        person.setNationalId(null);
        person.setPhone(null);
        person.setAddress(null);
        person.setNotes(null);
        person.setActive(false);
        personRepository.save(person);

        // Audit is part of the same transaction: a failed audit write rolls back the anonymization.
        auditEventService.record(authentication.getName(), "PERSON_ANONYMIZED",
                "Person", String.valueOf(personId), Map.of("personId", personId));
    }
}
