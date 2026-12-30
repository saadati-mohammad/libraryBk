package ir.iau.library.dto;

import ir.iau.library.entity.AuditEvent;

import java.time.Instant;

public record AuditEventDto(
        Long id,
        String actorUsername,
        String action,
        String entityType,
        String entityId,
        String detailJson,
        Instant createdAt) {
    public static AuditEventDto from(AuditEvent event) {
        return new AuditEventDto(event.getId(), event.getActorUsername(), event.getAction(),
                event.getEntityType(), event.getEntityId(), event.getDetailJson(), event.getCreatedAt());
    }
}
