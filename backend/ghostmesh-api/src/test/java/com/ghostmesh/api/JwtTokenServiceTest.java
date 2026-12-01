package com.ghostmesh.api;

import com.ghostmesh.api.infrastructure.security.GhostMeshPrincipal;
import com.ghostmesh.api.infrastructure.security.JwtTokenService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenServiceTest {

    @Test
    void generatesAndValidatesJwtToken() {
        JwtTokenService service = new JwtTokenService(
                "ghostmesh-test-jwt-secret-key-at-least-32-bytes-long", 3600);
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        GhostMeshPrincipal principal = new GhostMeshPrincipal(userId, "sre@ghostmesh.io", orgId, "ADMIN");

        String token = service.generateToken(principal);
        GhostMeshPrincipal parsed = service.parseAndValidate(token);

        assertThat(parsed.userId()).isEqualTo(userId);
        assertThat(parsed.organizationId()).isEqualTo(orgId);
        assertThat(parsed.email()).isEqualTo("sre@ghostmesh.io");
        assertThat(parsed.role()).isEqualTo("ADMIN");
    }
}
