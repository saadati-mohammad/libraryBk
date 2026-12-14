package ir.iau.library.controller;

import ir.iau.library.entity.Person;
import ir.iau.library.repository.*;
import lombok.RequiredArgsConstructor;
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

    @GetMapping("/export/{personId}")
    public Map<String, Object> export(@PathVariable Long personId) {
        Person p = personRepository.findById(personId).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Person not found"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("person", p);
        out.put("loans", loanRepository.findByPersonIdOrderByLoanDateDesc(personId));
        out.put("reservations", reservationRepository.findTop50ByPersonIdOrderByReservationDateDescIdDesc(personId));
        out.put("fines", fineRepository.findByPersonIdOrderByCreatedAtDesc(personId));
        return out;
    }

    @PostMapping("/anonymize/{personId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anonymize(@PathVariable Long personId) {
        Person p = personRepository.findById(personId).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Person not found"));
        p.setFirstName("deleted");
        p.setLastName("user");
        p.setEmail("deleted-" + personId + "@example.invalid");
        p.setNationalId(null);
        p.setPhone(null);
        p.setAddress(null);
        p.setNotes(null);
        p.setActive(false);
        personRepository.save(p);
    }
}
