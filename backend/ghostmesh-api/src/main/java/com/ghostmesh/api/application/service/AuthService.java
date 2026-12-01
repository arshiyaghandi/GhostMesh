package com.ghostmesh.api.application.service;

import com.ghostmesh.api.application.dto.ApiDtos.AuthResponse;
import com.ghostmesh.api.application.dto.ApiDtos.LoginRequest;
import com.ghostmesh.api.application.dto.ApiDtos.RegisterRequest;
import com.ghostmesh.api.infrastructure.persistence.entity.AuditLogEntity;
import com.ghostmesh.api.infrastructure.persistence.entity.UserEntity;
import com.ghostmesh.api.infrastructure.persistence.repository.AuditLogRepository;
import com.ghostmesh.api.infrastructure.persistence.repository.UserRepository;
import com.ghostmesh.api.infrastructure.security.GhostMeshPrincipal;
import com.ghostmesh.api.infrastructure.security.JwtTokenService;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {

    public static final UUID DEFAULT_ORG_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public AuthService(
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService
    ) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void ensureDemoAdminUser() {
        userRepository.findByEmail("admin@ghostmesh.io")
                .switchIfEmpty(Mono.defer(() -> {
                    Instant now = Instant.now();
                    UserEntity admin = new UserEntity(
                            null,
                            DEFAULT_ORG_ID,
                            "admin@ghostmesh.io",
                            passwordEncoder.encode("ghostmesh-admin"),
                            "GhostMesh SRE Admin",
                            "ADMIN",
                            true,
                            now,
                            now
                    );
                    return userRepository.save(admin);
                }))
                .subscribe(
                        user -> {},
                        err -> {} // Handled gracefully if DB isn't up during unit tests
                );
    }

    public Mono<AuthResponse> login(LoginRequest request, String correlationId) {
        return userRepository.findByEmail(request.email().toLowerCase())
                .filter(UserEntity::enabled)
                .filter(user -> passwordEncoder.matches(request.password(), user.passwordHash()))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials")))
                .flatMap(user -> audit(user.organizationId(), user.email(), "LOGIN", "USER", user.id().toString(), correlationId)
                        .thenReturn(toAuthResponse(user)));
    }

    public Mono<AuthResponse> register(RegisterRequest request, String correlationId) {
        String normalizedEmail = request.email().toLowerCase();
        UUID orgId = request.organizationId() != null ? request.organizationId() : DEFAULT_ORG_ID;

        return userRepository.findByEmail(normalizedEmail)
                .flatMap(existing -> Mono.<UserEntity>error(
                        new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered")))
                .switchIfEmpty(Mono.defer(() -> {
                    Instant now = Instant.now();
                    UserEntity entity = new UserEntity(
                            null,
                            orgId,
                            normalizedEmail,
                            passwordEncoder.encode(request.password()),
                            request.fullName(),
                            "ENGINEER",
                            true,
                            now,
                            now
                    );
                    return userRepository.save(entity);
                }))
                .flatMap(saved -> audit(saved.organizationId(), saved.email(), "REGISTER", "USER", saved.id().toString(), correlationId)
                        .thenReturn(toAuthResponse(saved)));
    }

    private AuthResponse toAuthResponse(UserEntity user) {
        GhostMeshPrincipal principal = new GhostMeshPrincipal(
                user.id(), user.email(), user.organizationId(), user.role());
        String token = jwtTokenService.generateToken(principal);
        return new AuthResponse(
                token,
                "Bearer",
                jwtTokenService.getExpirationSeconds(),
                user.id(),
                user.organizationId(),
                user.email(),
                user.role()
        );
    }

    private Mono<AuditLogEntity> audit(
            UUID orgId, String actor, String action, String resourceType, String resourceId, String correlationId
    ) {
        return auditLogRepository.save(new AuditLogEntity(
                null, orgId, actor, action, resourceType, resourceId, correlationId, Instant.now()
        ));
    }
}
