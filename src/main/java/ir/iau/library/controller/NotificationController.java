package ir.iau.library.controller;

import ir.iau.library.entity.Notification;
import ir.iau.library.security.AccessControl;
import ir.iau.library.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService service;

    @GetMapping
    public Page<Notification> list(Principal principal,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return service.list(AccessControl.requireUsername(principal), page, size);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(Principal principal) {
        return Map.of("count", service.unreadCount(AccessControl.requireUsername(principal)));
    }

    @PostMapping("/{id}/read")
    public Notification markRead(Principal principal, @PathVariable Long id) {
        return service.markRead(AccessControl.requireUsername(principal), id);
    }

    @PostMapping("/read-all")
    public Map<String, Integer> markAllRead(Principal principal) {
        return Map.of("updated", service.markAllRead(AccessControl.requireUsername(principal)));
    }
}
