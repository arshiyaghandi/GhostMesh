package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("organizations")
public record OrganizationEntity(
        @Id UUID id,
        String name,
        String slug,
        Instant createdAt,
        Instant updatedAt
) {
}
