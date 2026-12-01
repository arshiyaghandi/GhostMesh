package com.ghostmesh.api.presentation.controller;

import com.ghostmesh.api.application.dto.ApiDtos.RegisterServiceRequest;
import com.ghostmesh.api.application.service.ObservabilityService;
import com.ghostmesh.api.infrastructure.persistence.entity.MonitoredServiceEntity;
import com.ghostmesh.api.infrastructure.security.GhostMeshPrincipal;
import com.ghostmesh.api.infrastructure.web.CorrelationIdWebFilter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/services")
public class ServiceController {

    private final ObservabilityService observabilityService;

    public ServiceController(ObservabilityService observabilityService) {
        this.observabilityService = observabilityService;
    }

    @GetMapping
    public Flux<MonitoredServiceEntity> listServices(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId
    ) {
        return observabilityService.listServices(principal, environmentId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<MonitoredServiceEntity> registerService(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @Valid @RequestBody RegisterServiceRequest request,
            ServerWebExchange exchange
    ) {
        String cid = String.valueOf(exchange.getAttributes().getOrDefault(CorrelationIdWebFilter.CORRELATION_ATTR, ""));
        return observabilityService.registerService(principal, request, cid);
    }
}
