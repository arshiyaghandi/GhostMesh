package com.ghostmesh.api.infrastructure.security;

import java.util.UUID;

public record GhostMeshPrincipal(
        UUID userId,
        String email,
        UUID organizationId,
        String role
) {
}
