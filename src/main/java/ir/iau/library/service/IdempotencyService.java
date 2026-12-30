package ir.iau.library.service;

import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.repository.IdempotencyRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class IdempotencyService {
    private final IdempotencyRecordRepository repo;

    @Transactional(readOnly = true)
    public Optional<IdempotencyRecord> find(String scope, String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        return repo.findByScopeAndKey(scope, key);
    }

    /**
     * Reserve a unique key before the business mutation. Call inside the same transaction
     * as the mutation so a failed business operation rolls the reservation back too.
     */
    public String fingerprint(String... values) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String value : values) {
                byte[] bytes = value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
                digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    @Transactional
    public IdempotencyRecord reserve(String scope, String key) {
        return reserve(scope, key, null);
    }

    @Transactional
    public IdempotencyRecord reserve(String scope, String key, String requestFingerprint) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("An idempotency key is required");
        }
        IdempotencyRecord record = IdempotencyRecord.builder()
                .scope(scope)
                .key(key)
                .requestFingerprint(requestFingerprint)
                .statusCode(0)
                .responseBody("PENDING")
                .createdAt(Instant.now())
                .build();
        return repo.saveAndFlush(record);
    }

    @Transactional
    public void complete(IdempotencyRecord record, int statusCode, String body) {
        record.setStatusCode(statusCode);
        record.setResponseBody(body);
        repo.save(record);
    }
}
