package ir.iau.library.controller;

import ir.iau.library.dto.PersonDto;
import ir.iau.library.dto.PersonFilterDto;
import ir.iau.library.entity.Person;
import ir.iau.library.entity.MembershipPlan;
import ir.iau.library.repository.MembershipPlanRepository;
import ir.iau.library.service.EntityMapper;
import ir.iau.library.service.ImageContentType;
import ir.iau.library.service.PersonService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;

@RestController
@RequestMapping("/api/person")
public class PersonController {

    /**
     * Sortable properties: only the member's own persistent fields. A blank or unknown
     * value is rejected with a 400 rather than failing deep inside Spring Data as a 500.
     */
    private static final Set<String> SORTABLE_PROPERTIES = Set.of(
            "id", "firstName", "lastName", "email", "nationalId", "phone", "birthDate",
            "membershipDate", "membershipType", "address", "notes", "active");

    @Autowired
    private PersonService personService;

    @Autowired
    private EntityMapper entityMapper;

    @Autowired
    private MembershipPlanRepository membershipPlanRepository;

    @GetMapping
    public Page<PersonDto> listPersons(
            PersonFilterDto filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id,desc") String sort) {

        Pageable pageable = PageableFactory.of(page, size, sort, SORTABLE_PROPERTIES, Sort.Direction.DESC);

        // Map to DTOs so the LONGBLOB profile picture is never serialized into list responses.
        return entityMapper.toPersonDtoPage(personService.findAllFiltered(filter, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PersonDto> getPerson(@PathVariable Long id) {
        return personService.getPersonById(id)
                .map(entityMapper::toDto)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Serves the stored profile picture.
     *
     * <p>The read model omits the blob, so this endpoint is the only way for an authenticated
     * client to display a member photo. The media type is sniffed from the payload rather than
     * trusted from the upload header.
     *
     * @return 200 with the image bytes and the detected {@code Content-Type}, or 404 when the
     * member does not exist or has no picture
     */
    @GetMapping("/{id}/picture")
    public ResponseEntity<byte[]> getPersonPicture(@PathVariable Long id) {
        return personService.getProfilePicture(id)
                .map(bytes -> ResponseEntity.ok()
                        .contentType(ImageContentType.detect(bytes))
                        .cacheControl(CacheControl.noCache())
                        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                        .body(bytes))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping(consumes = {"multipart/form-data"})
    public ResponseEntity<PersonDto> createPerson(
            @Valid @RequestPart("person") PersonDto personDto,
            @RequestPart(value = "profilePicture", required = false) MultipartFile profilePicture) throws IOException {
        Person createdPerson = personService.createPerson(toEntity(personDto), profilePicture);
        return ResponseEntity.status(HttpStatus.CREATED).body(entityMapper.toDto(createdPerson));
    }

    @PutMapping(value = "/{id}", consumes = {"multipart/form-data"})
    public ResponseEntity<PersonDto> updatePerson(
            @PathVariable Long id,
            @Valid @RequestPart("person") PersonDto personDto,
            @RequestPart(value = "profilePicture", required = false) MultipartFile profilePicture) throws IOException {
        Person updatedPerson = personService.updatePerson(id, toEntity(personDto), profilePicture,
                Boolean.TRUE.equals(personDto.getMembershipPlanSpecified()));
        return ResponseEntity.ok(entityMapper.toDto(updatedPerson));
    }

    private Person toEntity(PersonDto dto) {
        if (dto == null) return null;
        MembershipPlan plan = dto.getMembershipPlanId() == null ? null
                : membershipPlanRepository.findById(dto.getMembershipPlanId())
                        .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("Membership plan not found"));
        return Person.builder()
                .id(dto.getId())
                .firstName(dto.getFirstName())
                .lastName(dto.getLastName())
                .email(dto.getEmail())
                .nationalId(dto.getNationalId())
                .phone(dto.getPhone())
                .birthDate(dto.getBirthDate())
                .membershipDate(dto.getMembershipDate())
                .membershipType(dto.getMembershipType())
                .membershipPlan(plan)
                .address(dto.getAddress())
                .notes(dto.getNotes())
                .active(dto.getActive())
                .build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePerson(@PathVariable Long id) {
        personService.deactivatePerson(id); // Soft delete
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<PersonDto> restorePerson(@PathVariable Long id) {
        return ResponseEntity.ok(entityMapper.toDto(personService.restorePerson(id)));
    }
}
