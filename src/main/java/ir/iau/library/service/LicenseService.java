
package ir.iau.library.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.Map;

@Service
public class LicenseService {
    @Value("${app.license.enabled:false}")
    private boolean enabled;
    @Value("${app.license.key:}")
    private String key;
    @Value("${app.license.expires-at:}")
    private String expiresAt;

    public Map<String, Object> status() {
        boolean expired = false;
        if (expiresAt != null && !expiresAt.isBlank()) {
            try { expired = Instant.parse(expiresAt).isBefore(Instant.now()); } catch (Exception ignored) {}
        }
        boolean valid = !enabled || (key != null && !key.isBlank() && !expired);
        return Map.of("enabled", enabled, "configured", key != null && !key.isBlank(), "expired", expired, "valid", valid, "readOnlyMode", enabled && (!valid));
    }
}
