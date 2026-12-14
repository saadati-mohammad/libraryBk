package ir.iau.library.controller;
import ir.iau.library.entity.NotificationPreference;
import ir.iau.library.repository.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications/preferences")
@RequiredArgsConstructor
public class NotificationPreferenceController {
    private final NotificationPreferenceRepository repo;

    @GetMapping("/{personId}")
    public NotificationPreference get(@PathVariable Long personId) {
        return repo.findByPersonId(personId).orElse(NotificationPreference.builder().personId(personId).emailEnabled(true).smsEnabled(false).pushEnabled(false).build());
    }

    @PutMapping("/{personId}")
    public NotificationPreference put(@PathVariable Long personId, @RequestBody NotificationPreference body) {
        NotificationPreference p = repo.findByPersonId(personId).orElse(NotificationPreference.builder().personId(personId).build());
        p.setEmailEnabled(body.getEmailEnabled());
        p.setSmsEnabled(body.getSmsEnabled());
        p.setPushEnabled(body.getPushEnabled());
        p.setQuietHoursStart(body.getQuietHoursStart());
        p.setQuietHoursEnd(body.getQuietHoursEnd());
        return repo.save(p);
    }
}
