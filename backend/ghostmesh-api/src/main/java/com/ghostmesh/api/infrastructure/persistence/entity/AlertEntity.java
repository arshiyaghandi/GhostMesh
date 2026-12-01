package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("alerts")
public record AlertEntity(
        @Id UUID id,
        UUID organizationId,
        UUID environmentId,
        UUID ruleId,
        String serviceName,
        String severity,
        String status,
        String title,
        String message,
        String fingerprint,
        Instant createdAt,
        Instant acknowledgedAt,
        Instant resolvedAt
) {
}
