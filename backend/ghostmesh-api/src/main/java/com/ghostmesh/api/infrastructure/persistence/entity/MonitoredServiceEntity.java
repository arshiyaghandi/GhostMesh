package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("monitored_services")
public record MonitoredServiceEntity(
        @Id UUID id,
        UUID organizationId,
        UUID environmentId,
        String serviceName,
        String displayName,
        String language,
        String ownerTeam,
        String healthStatus,
        double riskScore,
        Instant lastSeenAt,
        Instant createdAt,
        Instant updatedAt
) {
}
