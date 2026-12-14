
package ir.iau.library.controller;

import ir.iau.library.service.EmailVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/email-verification")
@RequiredArgsConstructor
public class EmailVerificationController {
    private final EmailVerificationService service;

    @PostMapping("/issue")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> issue(@RequestBody Map<String,String> body) {
        String email = body == null ? null : body.get("email");
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("email is required");
        }
        var t = service.issue(email);
        return Map.of("status","issued","email",t.getEmail(),"token",t.getToken(),"expiresAt",t.getExpiresAt().toString());
    }

    @PostMapping("/verify")
    public Map<String,Object> verify(@RequestBody Map<String,String> body) {
        String token = body == null ? null : body.get("token");
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("token is required");
        }
        boolean ok = service.verify(token);
        return Map.of("verified", ok);
    }
}
