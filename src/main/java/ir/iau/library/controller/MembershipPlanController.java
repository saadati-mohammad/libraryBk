package ir.iau.library.controller;

import ir.iau.library.dto.MembershipPlanDto;
import ir.iau.library.service.MembershipPlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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

    @PutMapping("/{id}")
    public MembershipPlanDto update(@PathVariable Long id, @RequestBody MembershipPlanDto dto) {
        return MembershipPlanDto.from(service.update(id, dto.toEntity()));
    }
}
