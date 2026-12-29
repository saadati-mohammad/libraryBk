package ir.iau.library.controller;

import ir.iau.library.dto.NotificationPreferenceRequest;
import ir.iau.library.entity.NotificationPreference;
import ir.iau.library.repository.MemberAccountRepository;
import ir.iau.library.repository.NotificationPreferenceRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;

@RestController
@RequestMapping("/api/notifications/preferences")
@RequiredArgsConstructor
public class NotificationPreferenceController {
    private final NotificationPreferenceRepository repo;
    private final MemberAccountRepository memberAccounts;

    @GetMapping("/me")
    public NotificationPreference getMine(Authentication authentication) {
        return getForPerson(requireOwnPerson(authentication, null));
    }

    @PutMapping("/me")
    public NotificationPreference putMine(@Valid @RequestBody NotificationPreferenceRequest body,
                                           Authentication authentication) {
        return saveForPerson(requireOwnPerson(authentication, null), body);
    }

    @GetMapping("/{personId}")
    public NotificationPreference get(@PathVariable Long personId, Authentication authentication) {
        return getForPerson(requireOwnPerson(authentication, personId));
    }

    @PutMapping("/{personId}")
    public NotificationPreference put(@PathVariable Long personId,
                                      @Valid @RequestBody NotificationPreferenceRequest body,
                                      Authentication authentication) {
        return saveForPerson(requireOwnPerson(authentication, personId), body);
    }

    private NotificationPreference getForPerson(Long personId) {
        return repo.findByPersonId(personId).orElse(NotificationPreference.builder()
                .personId(personId).emailEnabled(true).smsEnabled(false).pushEnabled(false).build());
    }

    private NotificationPreference saveForPerson(Long personId, NotificationPreferenceRequest body) {
        if ((body.quietHoursStart() == null) != (body.quietHoursEnd() == null)) {
            throw new IllegalArgumentException("Both quiet-hours boundaries must be supplied together");
        }
        NotificationPreference preference = repo.findByPersonId(personId)
                .orElse(NotificationPreference.builder().personId(personId).build());
        preference.setEmailEnabled(body.emailEnabled());
        preference.setSmsEnabled(body.smsEnabled());
        preference.setPushEnabled(body.pushEnabled());
        preference.setQuietHoursStart(body.quietHoursStart());
        preference.setQuietHoursEnd(body.quietHoursEnd());
        return repo.save(preference);
    }

    private Long requireOwnPerson(Authentication authentication, Long requestedPersonId) {
        if (authentication == null
                || !authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_MEMBER"))) {
            throw new AccessDeniedException("Only a member can manage their own notification preferences");
        }
        Long ownPersonId = memberAccounts.findByUsernameIgnoreCase(authentication.getName())
                .map(account -> account.getPerson().getId())
                .orElseThrow(() -> new AccessDeniedException("Member account not found"));
        if (requestedPersonId != null && !Objects.equals(ownPersonId, requestedPersonId)) {
            throw new AccessDeniedException("A member can only manage their own notification preferences");
        }
        return ownPersonId;
    }
}
