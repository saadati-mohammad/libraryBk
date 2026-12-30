package ir.iau.library.repository;

import ir.iau.library.entity.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    Optional<AuditEvent> findTopByOrderByIdDesc();

    @Query("""
            select event from AuditEvent event
            where (:entityType is null or lower(event.entityType) = lower(:entityType))
              and (:action is null or lower(event.action) like lower(concat('%', :action, '%')))
              and (:actor is null or lower(coalesce(event.actorUsername, '')) like lower(concat('%', :actor, '%')))
              and (:fromTime is null or event.createdAt >= :fromTime)
              and (:toTime is null or event.createdAt <= :toTime)
            """)
    Page<AuditEvent> search(@Param("entityType") String entityType,
                            @Param("action") String action,
                            @Param("actor") String actor,
                            @Param("fromTime") Instant fromTime,
                            @Param("toTime") Instant toTime,
                            Pageable pageable);
}
