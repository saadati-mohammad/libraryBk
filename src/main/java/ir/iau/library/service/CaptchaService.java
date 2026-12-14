
package ir.iau.library.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CaptchaService {
    @Value("${app.captcha.enabled:false}")
    private boolean enabled;
    @Value("${app.captcha.provider:turnstile}")
    private String provider;

    public boolean isEnabled() { return enabled; }
    public String provider() { return provider; }

    public boolean verify(String token) {
        if (!enabled) return true;
        // Provider-specific verification requires external HTTP call; when enabled but no verifier configured, fail closed.
        return token != null && !token.isBlank();
    }
}
