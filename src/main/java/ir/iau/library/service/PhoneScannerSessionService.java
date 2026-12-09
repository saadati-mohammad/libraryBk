package ir.iau.library.service;

import ir.iau.library.dto.ScannedBarcodeDto;
import ir.iau.library.dto.ScannerSessionDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Short-lived, in-memory barcode relay; it stores no account credentials or book data. */
@Service
public class PhoneScannerSessionService {
    private static final Duration SESSION_LIFETIME = Duration.ofMinutes(10);
    private static final int MAX_PENDING_SCANS = 50;
    // Retained until the pairing ends; never evict a key while retries are possible.
    private static final int MAX_IDEMPOTENCY_KEYS = 1024;
    private static final int MAX_ACTIVE_SESSIONS = 1_000;
    private static final int MAX_SESSIONS_PER_STAFF = 10;
    private static final long DUPLICATE_WINDOW_MILLIS = 1_200;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public ScannerSessionDto create() {
        return create(null);
    }

    public synchronized ScannerSessionDto create(String ownerUsername) {
        purgeExpired();
        if (sessions.size() >= MAX_ACTIVE_SESSIONS
                || ownerUsername != null && sessions.values().stream()
                        .filter(session -> ownerUsername.equals(session.ownerUsername)).count() >= MAX_SESSIONS_PER_STAFF) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many active scanner sessions; close an existing session and try again");
        }
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String id = UUID.randomUUID().toString();
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        Instant expiresAt = Instant.now().plus(SESSION_LIFETIME);
        sessions.put(id, new Session(token, expiresAt, ownerUsername));
        return new ScannerSessionDto(id, token, expiresAt);
    }

    public ScannedBarcodeDto submit(String id, String token, String rawBarcode) {
        return submit(id, token, rawBarcode, null);
    }

    public ScannedBarcodeDto submit(String id, String token, String rawBarcode, Long deviceId) {
        return submit(id, token, rawBarcode, deviceId, null);
    }

    public ScannedBarcodeDto submit(String id, String token, String rawBarcode, Long deviceId, String submissionId) {
        if (submissionId != null && !submissionId.matches("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid scanner submission id");
        }
        String key = submissionId == null ? null : submissionId.toLowerCase(Locale.ROOT);
        Session session = requireSession(id);
        if (!constantTimeEquals(session.token, token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid scanner pairing token");
        }
        String barcode = Isbn.normalize(rawBarcode);
        if (!Isbn.isValid(barcode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only valid ISBN-10 or ISBN-13 barcodes are accepted");
        }
        synchronized (session) {
            requireActive(id, session);
            if (session.deviceId != null && !session.deviceId.equals(deviceId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This scanner session is bound to another device");
            }
            if (deviceId != null && session.deviceId == null) session.deviceId = deviceId;
            if (key != null) {
                ScannedBarcodeDto previous = session.submissions.get(key);
                if (previous != null) {
                    if (!previous.barcode().equals(barcode)) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Scanner submission id was used for another barcode");
                    }
                    return previous;
                }
                if (session.submissions.size() >= MAX_IDEMPOTENCY_KEYS) {
                    throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Scanner session limit reached; start a new session");
                }
            }
            long now = System.currentTimeMillis();
            if (barcode.equals(session.lastBarcode) && now - session.lastScanMillis < DUPLICATE_WINDOW_MILLIS) {
                ScannedBarcodeDto duplicate = new ScannedBarcodeDto(session.sequence, barcode, Instant.ofEpochMilli(session.lastScanMillis));
                // Bind the new idempotency key to the existing scan so retries stay consistent.
                if (key != null) session.submissions.put(key, duplicate);
                return duplicate;
            }
            if (session.pending.size() >= MAX_PENDING_SCANS) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Desktop scanner queue is full");
            }
            session.sequence++;
            session.lastBarcode = barcode;
            session.lastScanMillis = now;
            ScannedBarcodeDto scan = new ScannedBarcodeDto(session.sequence, barcode, Instant.ofEpochMilli(now));
            session.pending.addLast(scan);
            if (key != null) session.submissions.put(key, scan);
            return scan;
        }
    }

    public List<ScannedBarcodeDto> poll(String id, long afterSequence) {
        return poll(id, afterSequence, null);
    }

    public List<ScannedBarcodeDto> poll(String id, long afterSequence, String ownerUsername) {
        Session session = requireSession(id);
        requireOwner(session, ownerUsername);
        synchronized (session) {
            requireActive(id, session);
            List<ScannedBarcodeDto> scans = new ArrayList<>();
            while (!session.pending.isEmpty()) {
                ScannedBarcodeDto next = session.pending.peekFirst();
                if (next.sequence() > afterSequence) break;
                session.pending.removeFirst();
            }
            for (ScannedBarcodeDto scan : session.pending) {
                if (scan.sequence() > afterSequence) scans.add(scan);
            }
            return List.copyOf(scans);
        }
    }

    public void close(String id) {
        Session session = sessions.get(id);
        if (session != null) synchronized (session) { sessions.remove(id, session); }
    }

    public void close(String id, String ownerUsername) {
        Session session = requireSession(id);
        requireOwner(session, ownerUsername);
        synchronized (session) {
            requireActive(id, session);
            sessions.remove(id, session);
        }
    }

    private void requireActive(String id, Session session) {
        if (sessions.get(id) != session || !session.expiresAt.isAfter(Instant.now())) {
            sessions.remove(id, session);
            throw new ResponseStatusException(HttpStatus.GONE, "Scanner pairing has expired");
        }
    }

    private void requireOwner(Session session, String ownerUsername) {
        if (session.ownerUsername != null && !session.ownerUsername.equals(ownerUsername)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Scanner session belongs to another staff account");
        }
    }

    private Session requireSession(String id) {
        Session session = sessions.get(id);
        if (session == null || !session.expiresAt.isAfter(Instant.now())) {
            sessions.remove(id);
            throw new ResponseStatusException(HttpStatus.GONE, "Scanner pairing has expired");
        }
        return session;
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        sessions.entrySet().removeIf(entry -> !entry.getValue().expiresAt.isAfter(now));
    }

    private static boolean constantTimeEquals(String expected, String candidate) {
        if (candidate == null) return false;
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
    }

    private static final class Session {
        private final String token;
        private final Instant expiresAt;
        private final String ownerUsername;
        private final ArrayDeque<ScannedBarcodeDto> pending = new ArrayDeque<>();
        private final Map<String, ScannedBarcodeDto> submissions = new HashMap<>();
        private long sequence;
        private String lastBarcode;
        private long lastScanMillis;
        private Long deviceId;

        private Session(String token, Instant expiresAt, String ownerUsername) {
            this.token = token;
            this.expiresAt = expiresAt;
            this.ownerUsername = ownerUsername;
        }
    }
}
