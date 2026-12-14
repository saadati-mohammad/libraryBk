
package ir.iau.library.controller;

import ir.iau.library.entity.TwoFactorSecret;
import ir.iau.library.repository.TwoFactorSecretRepository;
import ir.iau.library.service.TotpService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/2fa")
@RequiredArgsConstructor
public class TwoFactorController {
    private final TwoFactorSecretRepository repo;
    private final TotpService totpService;

    @PostMapping("/enroll/{personId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> enroll(@PathVariable Long personId) {
        String secret = totpService.generateSecret();
        TwoFactorSecret rec = repo.findByPersonId(personId).orElse(TwoFactorSecret.builder().personId(personId).createdAt(Instant.now()).build());
        rec.setSecret(secret);
        rec.setEnabled(false);
        repo.save(rec);
        return Map.of("personId", personId, "secret", secret, "otpauth", "otpauth://totp/libraryBk?secret=" + secret);
    }

    @PostMapping("/verify/{personId}")
    public Map<String,Object> verify(@PathVariable Long personId, @RequestBody Map<String,String> body) {
        TwoFactorSecret rec = repo.findByPersonId(personId).orElseThrow(() -> new jakarta.persistence.EntityNotFoundException("2FA not enrolled"));
        boolean ok = totpService.verify(rec.getSecret(), body.get("code"));
        if (ok) { rec.setEnabled(true); repo.save(rec); }
        return Map.of("verified", ok, "enabled", rec.getEnabled());
    }
}
