package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("anomalies")
public record AnomalyEntity(
        @Id UUID id,
        UUID organizationId,
        UUID environmentId,
        String serviceName,
        String metricName,
        String strategyName,
        double observedValue,
        double baselineValue,
        double deviationScore,
        double riskScore,
        String severity,
        String explanation,
        Instant detectedAt
) {
}
