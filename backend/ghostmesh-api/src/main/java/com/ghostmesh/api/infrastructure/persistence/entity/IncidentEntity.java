package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("incidents")
public record IncidentEntity(
        @Id UUID id,
        UUID organizationId,
        UUID environmentId,
        String title,
        String summary,
        String severity,
        String status,
        String primaryRootCauseService,
        double confidenceScore,
        String affectedServices,
        String evidence,
        String recommendedActions,
        Instant createdAt,
        Instant resolvedAt
) {
}
