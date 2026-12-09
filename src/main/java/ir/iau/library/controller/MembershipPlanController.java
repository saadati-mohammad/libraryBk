package ir.iau.library.controller;

import ir.iau.library.entity.MembershipPlan;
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
    public List<MembershipPlan> list() { return service.list(); }

    @GetMapping("/{id}")
    public MembershipPlan get(@PathVariable Long id) { return service.get(id); }

    @PostMapping
    public ResponseEntity<MembershipPlan> create(@RequestBody MembershipPlan plan) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(plan));
    }

    @PutMapping("/{id}")
    public MembershipPlan update(@PathVariable Long id, @RequestBody MembershipPlan plan) {
        return service.update(id, plan);
    }
}
