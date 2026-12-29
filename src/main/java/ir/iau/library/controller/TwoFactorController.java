package ir.iau.library.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Two-factor authentication is not yet a login requirement: the authentication flow does
 * not issue or verify a second-factor challenge and no recovery-code flow exists. Keep the
 * API fail-closed rather than letting an enrollment endpoint imply that accounts are protected.
 */
@RestController
@RequestMapping("/api/auth/2fa")
public class TwoFactorController {

    @PostMapping("/enroll/{personId}")
    public ResponseEntity<Map<String, String>> enroll(@PathVariable Long personId) {
        return unavailable();
    }

    @PostMapping("/verify/{personId}")
    public ResponseEntity<Map<String, String>> verify(@PathVariable Long personId) {
        return unavailable();
    }

    private ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(Map.of(
                "code", "TWO_FACTOR_LOGIN_NOT_IMPLEMENTED",
                "message", "Two-factor enrollment is disabled until login challenges, recovery and rate limiting are implemented."));
    }
}
