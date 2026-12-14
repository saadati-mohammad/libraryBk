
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

    public Optional<IdempotencyRecord> find(String scope, String key) {
        if (key == null || key.isBlank()) return Optional.empty();
        return repo.findByScopeAndKey(scope, key);
    }

    @Transactional
    public void save(String scope, String key, int statusCode, String body) {
        if (key == null || key.isBlank()) return;
        if (repo.findByScopeAndKey(scope, key).isPresent()) return;
        repo.save(IdempotencyRecord.builder().scope(scope).key(key).statusCode(statusCode).responseBody(body).createdAt(Instant.now()).build());
    }
}
