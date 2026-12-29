package ir.iau.library.service;

import ir.iau.library.dto.PersonFilterDto;
import ir.iau.library.entity.Person;
import ir.iau.library.entity.MembershipPlan;
import ir.iau.library.repository.PersonRepository;
import ir.iau.library.repository.MemberAccountRepository;
import ir.iau.library.specification.PersonSpecification;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;

@Service
@Transactional
public class PersonService {

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private MemberAccountRepository memberAccountRepository;

    public Page<Person> findAllFiltered(PersonFilterDto filter, Pageable pageable) {
        return personRepository.findAll(PersonSpecification.filter(filter), pageable);
    }

    public Optional<Person> getPersonById(Long id) {
        return personRepository.findById(id);
    }

    public Person createPerson(Person person, MultipartFile profilePicture) throws IOException {
        // Server-controlled fields: a client-supplied id would make save() a merge that
        // can overwrite an existing member (mass assignment).
        person.setId(null);
        person.setLoans(null);
        person.setActive(true);
        validateMembershipPlan(person.getMembershipPlan());
        if (person.getMembershipDate() == null) person.setMembershipDate(java.time.LocalDate.now());
        normalizePersonIdentity(person);
        ensureUniquePerson(person, null);

        if (profilePicture != null && !profilePicture.isEmpty()) {
            person.setProfilePicture(profilePicture.getBytes());
        }

        return personRepository.save(person);
    }

    public Person updatePerson(Long id, Person personDetails, MultipartFile profilePicture) throws IOException {
        return updatePerson(id, personDetails, profilePicture, false);
    }

    public Person updatePerson(Long id, Person personDetails, MultipartFile profilePicture,
                               boolean membershipPlanSpecified) throws IOException {
        Person person = personRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Person not found with id " + id));

        person.setFirstName(personDetails.getFirstName());
        person.setLastName(personDetails.getLastName());
        person.setEmail(personDetails.getEmail());
        person.setNationalId(personDetails.getNationalId());
        person.setPhone(personDetails.getPhone());
        person.setBirthDate(personDetails.getBirthDate());
        person.setMembershipType(personDetails.getMembershipType());
        if (membershipPlanSpecified) {
            MembershipPlan requestedPlan = personDetails.getMembershipPlan();
            if (requestedPlan != null && !Boolean.TRUE.equals(requestedPlan.getActive())
                    && (person.getMembershipPlan() == null
                    || !person.getMembershipPlan().getId().equals(requestedPlan.getId()))) {
                throw new IllegalArgumentException("An inactive membership plan cannot be newly assigned");
            }
            person.setMembershipPlan(requestedPlan);
        }
        person.setAddress(personDetails.getAddress());
        person.setNotes(personDetails.getNotes());
        if (personDetails.getActive() != null) {
            person.setActive(personDetails.getActive());
        }
        normalizePersonIdentity(person);
        ensureUniquePerson(person, id);

        // The member login name follows the staff-approved email change atomically.
        String email = person.getEmail();
        if (email != null && !email.isBlank()) {
            memberAccountRepository.findByPersonId(id).ifPresent(account ->
                    account.setUsername(email.strip().toLowerCase(java.util.Locale.ROOT)));
        }

        if (profilePicture != null && !profilePicture.isEmpty()) {
            person.setProfilePicture(profilePicture.getBytes());
        } else if (personDetails.getProfilePicture() == null) {
            // اگر عکس جدیدی آپلود نشده و در دیتای ارسالی هم عکس نال بود، یعنی حذف عکس
            person.setProfilePicture(null);
        }
        // در غیر این صورت، عکس قبلی باقی می ماند

        return personRepository.save(person);
    }

    public void deactivatePerson(Long id) {
        Person person = personRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Person not found with id " + id));
        person.setActive(false);
        personRepository.save(person);
    }

    public Person restorePerson(Long id) {
        Person person = personRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Person not found with id " + id));
        person.setActive(true);
        return personRepository.save(person);
    }

    private void validateMembershipPlan(MembershipPlan plan) {
        if (plan != null && !Boolean.TRUE.equals(plan.getActive())) {
            throw new IllegalArgumentException("An inactive membership plan cannot be assigned");
        }
    }

    private void normalizePersonIdentity(Person person) {
        if (person.getEmail() != null) {
            person.setEmail(person.getEmail().strip().toLowerCase(java.util.Locale.ROOT));
            if (person.getEmail().isBlank()) person.setEmail(null);
        }
        if (person.getNationalId() != null) {
            person.setNationalId(person.getNationalId().strip());
            if (person.getNationalId().isBlank()) person.setNationalId(null);
        }
        if (person.getPhone() != null) {
            person.setPhone(person.getPhone().strip());
            if (person.getPhone().isBlank()) person.setPhone(null);
        }
    }

    private void ensureUniquePerson(Person person, Long excludeId) {
        if (person.getEmail() != null) {
            boolean exists = personRepository.findByEmailInIgnoreCase(java.util.List.of(person.getEmail())).stream()
                    .anyMatch(p -> excludeId == null || !excludeId.equals(p.getId()));
            if (exists) throw new IllegalStateException("Another person already uses email " + person.getEmail());
        }
        if (person.getNationalId() != null) {
            boolean exists = personRepository.findByNationalIdIn(java.util.List.of(person.getNationalId())).stream()
                    .anyMatch(p -> excludeId == null || !excludeId.equals(p.getId()));
            if (exists) throw new IllegalStateException("Another person already uses nationalId " + person.getNationalId());
        }
    }

    /**
     * Reads the stored profile picture inside the service transaction, so the blob is
     * initialised while the persistence context is still open (the entity/blob must never be
     * dereferenced from a detached instance in the controller).
     *
     * @return the image bytes, or empty when the member has no picture
     */
    public Optional<byte[]> getProfilePicture(Long id) {
        return personRepository.findById(id)
                .map(Person::getProfilePicture)
                .filter(bytes -> bytes != null && bytes.length > 0);
    }
}
