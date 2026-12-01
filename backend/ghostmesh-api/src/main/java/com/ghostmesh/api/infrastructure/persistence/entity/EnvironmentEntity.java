package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("environments")
public record EnvironmentEntity(
        @Id UUID id,
        UUID organizationId,
        String name,
        String slug,
        Instant createdAt,
        Instant updatedAt
) {
}
