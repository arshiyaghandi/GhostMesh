package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("risk_assessments")
public record RiskAssessmentEntity(
        @Id UUID id,
        UUID organizationId,
        UUID environmentId,
        String serviceName,
        double riskScore,
        String riskLevel,
        String contributingSignals,
        String summary,
        Instant assessedAt
) {
}
