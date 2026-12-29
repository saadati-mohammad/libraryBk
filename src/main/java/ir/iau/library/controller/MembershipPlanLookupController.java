package ir.iau.library.controller;

import ir.iau.library.dto.MembershipPlanDto;
import ir.iau.library.service.MembershipPlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/membership-plans")
@RequiredArgsConstructor
public class MembershipPlanLookupController {
    private final MembershipPlanService service;

    @GetMapping
    public List<MembershipPlanDto> list() {
        return service.list().stream().map(MembershipPlanDto::from).toList();
    }

    @GetMapping
    public List<MembershipPlanDto> list() {
        return service.list().stream().map(MembershipPlanDto::from).toList();
    }

    @GetMapping("/active")
    public List<MembershipPlanDto> activePlans() {
        return service.listActive().stream().map(MembershipPlanDto::from).toList();
    }
}
