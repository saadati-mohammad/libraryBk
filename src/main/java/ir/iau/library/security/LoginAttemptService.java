package ir.iau.library.security;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple in-memory login lockout policy (best-effort, single-node).
 * Production hardening: replace with distributed/shared store.
 */
@Component
public class LoginAttemptService {
    private static final int MAX_FAILURES = 10;
    private static final long LOCK_SECONDS = 15 * 60;

    private static final class Entry {
        int failures;
        Instant lockedUntil;
    }

    private final Map<String, Entry> byKey = new ConcurrentHashMap<>();

    public synchronized boolean isLocked(String username) {
        Entry e = byKey.get(normalize(username));
        if (e == null || e.lockedUntil == null) return false;
        if (Instant.now().isAfter(e.lockedUntil)) {
            byKey.remove(normalize(username));
            return false;
        }
        return true;
    }

    public synchronized void recordFailure(String username) {
        String key = normalize(username);
        Entry e = byKey.computeIfAbsent(key, k -> new Entry());
        e.failures++;
        if (e.failures >= MAX_FAILURES) {
            e.lockedUntil = Instant.now().plusSeconds(LOCK_SECONDS);
        }
    }

    public synchronized void recordSuccess(String username) {
        byKey.remove(normalize(username));
    }

    private String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
