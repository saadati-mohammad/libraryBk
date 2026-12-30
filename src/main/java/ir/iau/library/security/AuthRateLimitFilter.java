package ir.iau.library.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.iau.library.dto.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;

/** Per-process abuse throttle for public credential endpoints. Never trusts client-supplied IP headers. */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private final ObjectMapper mapper;
    private final int loginLimit;
    private final Duration loginWindow;
    private final int resetLimit;
    private final Duration resetWindow;
    private final int deviceLimit;
    private final Duration deviceWindow;
    // Registration performs database writes and a costly password hash; keep it bounded
    // independently of login and password-recovery attempts.
    @Value("${app.security.rate-limit.registration.limit:10}")
    private int registrationLimit = 10;
    @Value("${app.security.rate-limit.registration.window:PT1H}")
    private Duration registrationWindow = Duration.ofHours(1);
    @Value("${app.security.rate-limit.email-verification.limit:10}")
    private int emailVerificationLimit = 10;
    @Value("${app.security.rate-limit.email-verification.window:PT1H}")
    private Duration emailVerificationWindow = Duration.ofHours(1);
    @Value("${app.security.rate-limit.staff-invitation.limit:5}")
    private int staffInvitationLimit = 5;
    @Value("${app.security.rate-limit.staff-invitation.window:PT1H}")
    private Duration staffInvitationWindow = Duration.ofHours(1);
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public AuthRateLimitFilter(ObjectMapper mapper,
            @Value("${app.security.rate-limit.login.limit:20}") int loginLimit,
            @Value("${app.security.rate-limit.login.window:PT15M}") Duration loginWindow,
            @Value("${app.security.rate-limit.reset.limit:5}") int resetLimit,
            @Value("${app.security.rate-limit.reset.window:PT1H}") Duration resetWindow,
            @Value("${app.security.rate-limit.device.limit:60}") int deviceLimit,
            @Value("${app.security.rate-limit.device.window:PT1M}") Duration deviceWindow) {
        this.mapper = mapper;
        this.loginLimit = Math.max(1, loginLimit);
        this.loginWindow = loginWindow.isNegative() || loginWindow.isZero() ? Duration.ofMinutes(15) : loginWindow;
        this.resetLimit = Math.max(1, resetLimit);
        this.resetWindow = resetWindow.isNegative() || resetWindow.isZero() ? Duration.ofHours(1) : resetWindow;
        this.deviceLimit = Math.max(1, deviceLimit);
        this.deviceWindow = deviceWindow.isNegative() || deviceWindow.isZero() ? Duration.ofMinutes(1) : deviceWindow;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return true;
        String path = request.getRequestURI();
        return !"/api/auth/login".equals(path) && !"/api/auth/forgot-password".equals(path)
                && !"/api/auth/reset-password".equals(path) && !"/api/auth/register".equals(path)
                && !path.matches("/api/auth/email-verification/(issue|request|verify)")
                && !"/api/auth/staff-invitations/accept".equals(path)
                && !path.matches("/api/device-inputs/\\d+/heartbeat")
                && !path.matches("/api/phone-scanner/sessions/[0-9a-fA-F-]{36}/scans");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean login = "/api/auth/login".equals(path);
        boolean registration = "/api/auth/register".equals(path);
        boolean emailVerification = path.startsWith("/api/auth/email-verification/");
        boolean staffInvitation = "/api/auth/staff-invitations/accept".equals(path);
        boolean device = path.startsWith("/api/device-inputs/") || path.startsWith("/api/phone-scanner/sessions/");
        Duration window = login ? loginWindow : registration ? safeRegistrationWindow()
                : emailVerification ? safeEmailVerificationWindow() : staffInvitation ? safeStaffInvitationWindow()
                : device ? deviceWindow : resetWindow;
        int limit = login ? loginLimit : registration ? Math.max(1, registrationLimit)
                : emailVerification ? Math.max(1, emailVerificationLimit)
                : staffInvitation ? Math.max(1, staffInvitationLimit) : device ? deviceLimit : resetLimit;
        String scope = path.startsWith("/api/device-inputs/") ? "/api/device-inputs/*/heartbeat"
                : path.startsWith("/api/phone-scanner/sessions/") ? "/api/phone-scanner/sessions/*/scans"
                : path;
        String key = scope + "|" + request.getRemoteAddr();
        long now = System.currentTimeMillis();
        Window bucket = windows.computeIfAbsent(key, ignored -> new Window());
        long retryMillis;
        synchronized (bucket) {
            long cutoff = now - window.toMillis();
            while (!bucket.events.isEmpty() && bucket.events.peekFirst() <= cutoff) bucket.events.removeFirst();
            if (bucket.events.size() >= limit) {
                retryMillis = Math.max(1, window.toMillis() - (now - bucket.events.peekFirst()));
            } else {
                bucket.events.addLast(now);
                retryMillis = 0;
            }
        }
        if (retryMillis > 0) {
            response.setStatus(429);
            response.setHeader("Retry-After", Long.toString(Math.max(1, (retryMillis + 999) / 1000)));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            mapper.writeValue(response.getWriter(), ApiResponse.error("درخواست‌های زیادی ثبت شده است؛ کمی بعد دوباره تلاش کنید."));
            return;
        }
        if (windows.size() > 10_000) prune(now);
        chain.doFilter(request, response);
    }

    private Duration safeRegistrationWindow() {
        return registrationWindow == null || registrationWindow.isNegative() || registrationWindow.isZero()
                ? Duration.ofHours(1) : registrationWindow;
    }

    private Duration safeEmailVerificationWindow() {
        return emailVerificationWindow == null || emailVerificationWindow.isNegative() || emailVerificationWindow.isZero()
                ? Duration.ofHours(1) : emailVerificationWindow;
    }

    private Duration safeStaffInvitationWindow() {
        return staffInvitationWindow == null || staffInvitationWindow.isNegative() || staffInvitationWindow.isZero()
                ? Duration.ofHours(1) : staffInvitationWindow;
    }

    private void prune(long now) {
        windows.forEach((key, bucket) -> {
            synchronized (bucket) {
                Duration longestWindow = loginWindow.compareTo(resetWindow) >= 0 ? loginWindow : resetWindow;
                if (deviceWindow.compareTo(longestWindow) > 0) longestWindow = deviceWindow;
                if (safeRegistrationWindow().compareTo(longestWindow) > 0) longestWindow = safeRegistrationWindow();
                if (safeEmailVerificationWindow().compareTo(longestWindow) > 0) longestWindow = safeEmailVerificationWindow();
                if (safeStaffInvitationWindow().compareTo(longestWindow) > 0) longestWindow = safeStaffInvitationWindow();
                if (bucket.events.isEmpty() || now - bucket.events.peekLast() > longestWindow.toMillis()) {
                    windows.remove(key, bucket);
                }
            }
        });
    }

    private static final class Window {
        private final ArrayDeque<Long> events = new ArrayDeque<>();
    }
}
