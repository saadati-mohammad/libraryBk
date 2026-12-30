package ir.iau.library.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ir.iau.library.dto.AuditEventDto;
import ir.iau.library.entity.AuditEvent;
import ir.iau.library.repository.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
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
        String prevHash = repository.findTopByOrderByIdDesc().map(AuditEvent::getEntryHash).orElse("GENESIS");
        Instant now = Instant.now();
        String entryHash = sha256(prevHash + "|" + actorUsername + "|" + action + "|" + entityType + "|" + entityId + "|" + json + "|" + now);
        repository.save(AuditEvent.builder()
                .actorUsername(actorUsername)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .detailJson(json)
                .prevHash(prevHash)
                .entryHash(entryHash)
                .createdAt(now)
                .build());
    }

    private static String sha256(String value) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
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
    public Page<AuditEventDto> list(String entityType, String action, String actor,
                                    Instant fromTime, Instant toTime, int page, int size) {
        validateRange(fromTime, toTime);
        var pageable = PageRequest.of(Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return repository.search(normalize(entityType), normalize(action), normalize(actor),
                fromTime, toTime, pageable).map(AuditEventDto::from);
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(String entityType, String action, String actor,
                            Instant fromTime, Instant toTime) {
        validateRange(fromTime, toTime);
        // CSV export is intentionally bounded to prevent an unbounded admin download.
        var page = repository.search(normalize(entityType), normalize(action), normalize(actor),
                fromTime, toTime, PageRequest.of(0, 5000,
                        Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("id,createdAt,actorUsername,action,entityType,entityId\r\n");
        for (AuditEvent event : page.getContent()) {
            csv.append(cell(event.getId())).append(',')
                    .append(cell(event.getCreatedAt())).append(',')
                    .append(cell(event.getActorUsername())).append(',')
                    .append(cell(event.getAction())).append(',')
                    .append(cell(event.getEntityType())).append(',')
                    .append(cell(event.getEntityId())).append("\r\n");
        }
        if (page.hasNext()) {
            csv.append("\r\n").append(cell("TRUNCATED"))
                    .append(',').append(cell("Export is limited to 5000 newest matching rows"))
                    .append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }

    private static void validateRange(Instant fromTime, Instant toTime) {
        if (fromTime != null && toTime != null && fromTime.isAfter(toTime)) {
            throw new IllegalArgumentException("fromTime must be before or equal to toTime");
        }
    }

    private static String cell(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        // Prevent spreadsheet formula injection in exported audit data.
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
