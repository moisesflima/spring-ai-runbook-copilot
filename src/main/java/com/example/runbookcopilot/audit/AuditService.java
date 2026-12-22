package com.example.runbookcopilot.audit;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Service for audit logging.
 */
@Service
@Transactional
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Logs an audit action.
     */
    public void logAction(String action, String incidentId, String actor, Map<String, Object> details) {
        AuditLog log = new AuditLog(action, incidentId, actor, details);
        auditLogRepository.save(log);
    }

    /**
     * Audit log entity.
     */
    @Entity
    @Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_incident", columnList = "incident_id"),
        @Index(name = "idx_audit_actor", columnList = "actor"),
        @Index(name = "idx_audit_action", columnList = "action"),
        @Index(name = "idx_audit_timestamp", columnList = "timestamp")
    })
    public static class AuditLog {

        @Id
        @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
        private UUID id;

        @NotBlank
        @Column(name = "action", nullable = false, length = 50)
        private String action;

        @NotBlank
        @Column(name = "incident_id", nullable = false, length = 100)
        private String incidentId;

        @NotBlank
        @Column(name = "actor", nullable = false, length = 100)
        private String actor;

        @NotNull
        @Column(name = "details", nullable = false, columnDefinition = "jsonb")
        private String details;

        @NotNull
        @Column(name = "timestamp", nullable = false)
        private Instant timestamp;

        protected AuditLog() {
            // JPA required
        }

        public AuditLog(String action, String incidentId, String actor, Map<String, Object> details) {
            this.id = UUID.randomUUID();
            this.action = action;
            this.incidentId = incidentId;
            this.actor = actor;
            this.details = toJson(details);
            this.timestamp = Instant.now();
        }

        public UUID getId() {
            return id;
        }

        public String getAction() {
            return action;
        }

        public String getIncidentId() {
            return incidentId;
        }

        public String getActor() {
            return actor;
        }

        public String getDetails() {
            return details;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        private String toJson(Map<String, Object> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (!first) sb.append(",");
                sb.append("\"").append(entry.getKey()).append("\":");
                Object value = entry.getValue();
                if (value instanceof String) {
                    sb.append("\"").append(value).append("\"");
                } else if (value instanceof Number || value instanceof Boolean) {
                    sb.append(value);
                } else {
                    sb.append("\"").append(value.toString()).append("\"");
                }
                first = false;
            }
            sb.append("}");
            return sb.toString();
        }
    }

    /**
     * Repository for audit logs.
     */
    public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
        List<AuditLog> findByIncidentId(String incidentId);
        List<AuditLog> findByActor(String actor);
        List<AuditLog> findByAction(String action);
    }
}