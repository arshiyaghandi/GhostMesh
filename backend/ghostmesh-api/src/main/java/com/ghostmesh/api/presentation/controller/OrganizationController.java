package com.ghostmesh.api.presentation.controller;

import com.ghostmesh.api.application.dto.ApiDtos.CreateEnvironmentRequest;
import com.ghostmesh.api.application.service.ObservabilityService;
import com.ghostmesh.api.infrastructure.persistence.entity.EnvironmentEntity;
import com.ghostmesh.api.infrastructure.persistence.entity.OrganizationEntity;
import com.ghostmesh.api.infrastructure.security.GhostMeshPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1")
public class OrganizationController {

    private final ObservabilityService observabilityService;

    public OrganizationController(ObservabilityService observabilityService) {
        this.observabilityService = observabilityService;
    }

    @GetMapping("/organizations/current")
    public Mono<OrganizationEntity> currentOrganization(@AuthenticationPrincipal GhostMeshPrincipal principal) {
        return observabilityService.getOrganization(principal);
    }

    @GetMapping("/environments")
    public Flux<EnvironmentEntity> listEnvironments(@AuthenticationPrincipal GhostMeshPrincipal principal) {
        return observabilityService.listEnvironments(principal);
    }

    @PostMapping("/environments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public Mono<EnvironmentEntity> createEnvironment(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @Valid @RequestBody CreateEnvironmentRequest request
    ) {
        return observabilityService.createEnvironment(principal, request);
    }
}
