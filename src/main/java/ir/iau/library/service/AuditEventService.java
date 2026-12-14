package ir.iau.library.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.iau.library.entity.AuditEvent;
import ir.iau.library.repository.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditEventService {
    private final AuditEventRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void record(String actorUsername, String action, String entityType, String entityId, Map<String, Object> detail) {
        String json = null;
        if (detail != null && !detail.isEmpty()) {
            try { json = objectMapper.writeValueAsString(detail); }
            catch (JsonProcessingException ignored) { json = String.valueOf(detail); }
        }
        repository.save(AuditEvent.builder()
                .actorUsername(actorUsername)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .detailJson(json)
                .createdAt(Instant.now())
                .build());
    }

    /** Best-effort audit recording: never breaks the main business flow. */
    public void recordSafe(String actorUsername, String action, String entityType, String entityId, Map<String, Object> detail) {
        try {
            record(actorUsername, action, entityType, entityId, detail);
        } catch (Exception e) {
            log.warn("Audit record failed (action={}, entity={}/{}): {}", action, entityType, entityId, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Page<AuditEvent> list(String entityType, int page, int size) {
        var pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        if (entityType == null || entityType.isBlank()) {
            return repository.findAllByOrderByCreatedAtDesc(pageable);
        }
        return repository.findByEntityTypeOrderByCreatedAtDesc(entityType.trim(), pageable);
    }
}
