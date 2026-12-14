
package ir.iau.library.service;

import ir.iau.library.entity.EmailVerificationToken;
import ir.iau.library.repository.EmailVerificationTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {
    private final EmailVerificationTokenRepository repo;

    @Transactional
    public EmailVerificationToken issue(String email) {
        EmailVerificationToken t = EmailVerificationToken.builder()
                .email(email.trim().toLowerCase())
                .token(UUID.randomUUID().toString().replace("-",""))
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .build();
        return repo.save(t);
    }

    @Transactional
    public boolean verify(String token) {
        EmailVerificationToken t = repo.findByToken(token).orElse(null);
        if (t == null) return false;
        if (t.getUsedAt() != null) return false;
        if (t.getExpiresAt().isBefore(Instant.now())) return false;
        t.setUsedAt(Instant.now());
        repo.save(t);
        return true;
    }
}
