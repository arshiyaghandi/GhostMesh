package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("service_dependencies")
public record ServiceDependencyEntity(
        @Id UUID id,
        UUID organizationId,
        UUID environmentId,
        String sourceService,
        String targetService,
        String protocol,
        long callCount,
        double avgLatencyMs,
        double errorRate,
        Instant lastObservedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
