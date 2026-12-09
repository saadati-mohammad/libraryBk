package ir.iau.library.controller;

import ir.iau.library.entity.AppSetting;
import ir.iau.library.service.AppSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/settings")
@RequiredArgsConstructor
public class AppSettingController {
    private final AppSettingService service;

    @GetMapping
    public List<AppSetting> list() { return service.list(); }

    @GetMapping("/{key}")
    public AppSetting get(@PathVariable String key) { return service.get(key); }

    @PutMapping("/{key}")
    public AppSetting put(@PathVariable String key, @RequestBody Map<String, String> body, Authentication auth) {
        String actor = auth != null ? auth.getName() : null;
        return service.put(key, body.get("value"), body.get("description"), actor);
    }
}
