package ir.iau.library.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Consent evidence must be bound to a verified account identity and an explicit policy
 * version. The current scaffold trusts a caller-supplied email, so it must not claim
 * legally meaningful acceptance.
 */
@RestController
@RequestMapping("/api/public/consent")
public class ConsentController {

    @PostMapping
    public ResponseEntity<Map<String, String>> accept() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).body(Map.of(
                "code", "VERIFIED_CONSENT_CAPTURE_NOT_IMPLEMENTED",
                "message", "Consent capture is disabled until identity, policy version and evidence are bound to a verified account."));
    }
}
