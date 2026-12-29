package ir.iau.library.controller;

import ir.iau.library.entity.TwoFactorSecret;
import ir.iau.library.repository.MemberAccountRepository;
import ir.iau.library.repository.TwoFactorSecretRepository;
import ir.iau.library.service.TotpService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/auth/2fa")
@RequiredArgsConstructor
public class TwoFactorController {
    private final TwoFactorSecretRepository repo;
    private final MemberAccountRepository memberAccounts;
    private final TotpService totpService;

    @PostMapping("/enroll/{personId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> enroll(@PathVariable Long personId, Authentication authentication) {
        requireOwnPerson(authentication, personId);
        String secret = totpService.generateSecret();
        TwoFactorSecret record = repo.findByPersonId(personId)
                .orElse(TwoFactorSecret.builder().personId(personId).createdAt(Instant.now()).build());
        record.setSecret(secret);
        record.setEnabled(false);
        repo.save(record);
        return Map.of("personId", personId, "secret", secret,
                "otpauth", "otpauth://totp/libraryBk?secret=" + secret);
    }

    @PostMapping("/verify/{personId}")
    public Map<String, Object> verify(@PathVariable Long personId,
                                      @RequestBody Map<String, String> body,
                                      Authentication authentication) {
        requireOwnPerson(authentication, personId);
        String code = body == null ? null : body.get("code");
        if (code == null || !code.matches("\\d{6}")) {
            throw new IllegalArgumentException("A six-digit authenticator code is required");
        }
        TwoFactorSecret record = repo.findByPersonId(personId)
                .orElseThrow(() -> new EntityNotFoundException("2FA not enrolled"));
        boolean verified = totpService.verify(record.getSecret(), code);
        if (verified) {
            record.setEnabled(true);
            repo.save(record);
        }
        return Map.of("verified", verified, "enabled", Boolean.TRUE.equals(record.getEnabled()));
    }

    private void requireOwnPerson(Authentication authentication, Long personId) {
        if (authentication == null
                || !authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_MEMBER"))) {
            throw new AccessDeniedException("Only the authenticated member can manage their own second factor");
        }
        Long ownPersonId = memberAccounts.findByUsernameIgnoreCase(authentication.getName())
                .map(account -> account.getPerson().getId())
                .orElseThrow(() -> new AccessDeniedException("Member account not found"));
        if (!Objects.equals(ownPersonId, personId)) {
            throw new AccessDeniedException("A member can only manage their own second factor");
        }
    }
}
