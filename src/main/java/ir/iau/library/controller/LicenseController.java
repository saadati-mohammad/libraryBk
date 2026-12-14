
package ir.iau.library.controller;
import ir.iau.library.service.LicenseService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/license")
@RequiredArgsConstructor
public class LicenseController {
    private final LicenseService licenseService;
    @GetMapping
    public Map<String, Object> status() { return licenseService.status(); }
}
