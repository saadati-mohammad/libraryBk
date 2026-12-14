package ir.iau.library.controller;

import ir.iau.library.service.StaffInvitationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/staff-invitations")
@RequiredArgsConstructor
public class StaffInvitationAcceptController {
    private final StaffInvitationService service;

    @PostMapping("/accept")
    public Map<String,Object> accept(@RequestBody Map<String,String> body) {
        String token = body == null ? null : body.get("token");
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("token is required");
        }
        var inv = service.accept(token);
        return Map.of("accepted", true, "email", inv.getEmail(), "role", inv.getRole());
    }
}
