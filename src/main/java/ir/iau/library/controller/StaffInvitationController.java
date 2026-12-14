
package ir.iau.library.controller;

import ir.iau.library.service.StaffInvitationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/staff-invitations")
@RequiredArgsConstructor
public class StaffInvitationController {
    private final StaffInvitationService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> invite(@RequestBody Map<String,String> body) {
        var inv = service.invite(body.get("email"), body.getOrDefault("role","LIBRARIAN"));
        return Map.of("id", inv.getId(), "email", inv.getEmail(), "role", inv.getRole(), "token", inv.getToken(), "expiresAt", inv.getExpiresAt().toString());
    }

    @PostMapping("/accept")
    public Map<String,Object> accept(@RequestBody Map<String,String> body) {
        var inv = service.accept(body.get("token"));
        return Map.of("accepted", true, "email", inv.getEmail(), "role", inv.getRole());
    }
}
