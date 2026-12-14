package ir.iau.library.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "audit_event")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AuditEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_username", length = 254)
    private String actorUsername;

    @Column(nullable = false, length = 120)
    private String action;

    @Column(name = "entity_type", nullable = false, length = 120)
    private String entityType;

    @Column(name = "entity_id", length = 120)
    private String entityId;

    @Column(name = "detail_json", length = 65535)
    @Lob
    private String detailJson;

    @Column(name = "prev_hash", length = 128)
    private String prevHash;

    @Column(name = "entry_hash", length = 128)
    private String entryHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
