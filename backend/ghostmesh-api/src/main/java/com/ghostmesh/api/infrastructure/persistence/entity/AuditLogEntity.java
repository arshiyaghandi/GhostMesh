package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("audit_logs")
public record AuditLogEntity(
        @Id UUID id,
        UUID organizationId,
        String actorEmail,
        String action,
        String resourceType,
        String resourceId,
        String correlationId,
        Instant createdAt
) {
}
