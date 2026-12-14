
package ir.iau.library.service;

import ir.iau.library.entity.StaffInvitation;
import ir.iau.library.repository.StaffInvitationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StaffInvitationService {
    private final StaffInvitationRepository repo;

    @Transactional
    public StaffInvitation invite(String email, String role) {
        StaffInvitation inv = StaffInvitation.builder()
                .email(email.trim().toLowerCase())
                .role(role == null ? "LIBRARIAN" : role.trim().toUpperCase())
                .token(UUID.randomUUID().toString().replace("-",""))
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plus(48, ChronoUnit.HOURS))
                .build();
        return repo.save(inv);
    }

    @Transactional
    public StaffInvitation accept(String token) {
        StaffInvitation inv = repo.findByToken(token).orElseThrow(() -> new IllegalArgumentException("Invalid token"));
        if (inv.getAcceptedAt() != null) throw new IllegalStateException("Already accepted");
        if (inv.getExpiresAt().isBefore(Instant.now())) throw new IllegalStateException("Expired");
        inv.setAcceptedAt(Instant.now());
        return repo.save(inv);
    }
}
