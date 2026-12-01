package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("alert_rules")
public record AlertRuleEntity(
        @Id UUID id,
        UUID organizationId,
        UUID environmentId,
        String name,
        String servicePattern,
        String metricName,
        double minRiskScore,
        String severity,
        int cooldownSeconds,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
