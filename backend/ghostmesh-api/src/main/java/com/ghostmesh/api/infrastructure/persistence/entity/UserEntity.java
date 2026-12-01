package com.ghostmesh.api.infrastructure.persistence.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("users")
public record UserEntity(
        @Id UUID id,
        UUID organizationId,
        String email,
        String passwordHash,
        String fullName,
        String role,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
