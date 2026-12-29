package ir.iau.library.service;

import ir.iau.library.entity.IdempotencyRecord;
import ir.iau.library.repository.IdempotencyRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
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
    @Transactional
    public IdempotencyRecord reserve(String scope, String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("An idempotency key is required");
        }
        IdempotencyRecord record = IdempotencyRecord.builder()
                .scope(scope)
                .key(key)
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
