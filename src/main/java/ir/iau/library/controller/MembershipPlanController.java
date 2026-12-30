package ir.iau.library.controller;

import ir.iau.library.dto.MembershipPlanDto;
import ir.iau.library.service.MembershipPlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import ir.iau.library.dto.BulkMembershipAssignmentRequest;

@RestController
@RequestMapping("/api/admin/membership-plans")
@RequiredArgsConstructor
public class MembershipPlanController {
    private final MembershipPlanService service;

    @GetMapping
    public List<MembershipPlanDto> list() {
        return service.list().stream().map(MembershipPlanDto::from).toList();
    }

    @GetMapping("/{id}")
    public MembershipPlanDto get(@PathVariable Long id) {
        return MembershipPlanDto.from(service.get(id));
    }

    @PostMapping
    public ResponseEntity<MembershipPlanDto> create(@RequestBody MembershipPlanDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(MembershipPlanDto.from(service.create(dto.toEntity())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PutMapping("/assignments")
    public MembershipPlanService.AssignmentResult assignMembers(
            @Valid @RequestBody BulkMembershipAssignmentRequest request,
            Authentication authentication) {
        return service.assignMembers(request.planId(), request.personIds(), authentication.getName());
    }

    @PutMapping("/{id}")
    public MembershipPlanDto update(@PathVariable Long id, @RequestBody MembershipPlanDto dto) {
        return MembershipPlanDto.from(service.update(id, dto.toEntity()));
    }
}
