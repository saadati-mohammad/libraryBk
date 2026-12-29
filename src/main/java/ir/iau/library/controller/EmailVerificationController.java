package ir.iau.library.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Email verification must issue a one-time token through a configured mail channel.
 * Returning the raw token in an API response would expose the proof to the caller/client
 * and is not an acceptable production verification flow.
 */
@RestController
@RequestMapping("/api/auth/email-verification")
public class EmailVerificationController {

    @PostMapping("/issue")
    public ResponseEntity<Map<String, String>> issue() {
        return unavailable();
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, String>> verify() {
        return unavailable();
    }

    private ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(Map.of(
                "code", "EMAIL_VERIFICATION_DELIVERY_NOT_IMPLEMENTED",
                "message", "Email verification is disabled until one-time tokens are delivered through a configured mail provider."));
    }
}
