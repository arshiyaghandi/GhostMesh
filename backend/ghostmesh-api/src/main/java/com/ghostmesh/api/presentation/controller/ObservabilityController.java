package com.ghostmesh.api.presentation.controller;

import com.ghostmesh.api.application.dto.ApiDtos.CreateAlertRuleRequest;
import com.ghostmesh.api.application.dto.ApiDtos.DashboardSummary;
import com.ghostmesh.api.application.dto.ApiDtos.TopologyGraphDto;
import com.ghostmesh.api.application.service.ObservabilityService;
import com.ghostmesh.api.infrastructure.persistence.entity.*;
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
@RequestMapping("/api/v1")
public class ObservabilityController {

    private final ObservabilityService observabilityService;

    public ObservabilityController(ObservabilityService observabilityService) {
        this.observabilityService = observabilityService;
    }

    @GetMapping("/dashboard/summary")
    public Mono<DashboardSummary> dashboardSummary(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId
    ) {
        return observabilityService.getDashboardSummary(principal, environmentId);
    }

    @GetMapping("/topology")
    public Mono<TopologyGraphDto> topologyGraph(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId
    ) {
        return observabilityService.getTopologyGraph(principal, environmentId);
    }

    @GetMapping("/anomalies")
    public Flux<AnomalyEntity> listAnomalies(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId,
            @RequestParam(required = false) String serviceName
    ) {
        return observabilityService.listAnomalies(principal, environmentId, serviceName);
    }

    @GetMapping("/risk-assessments")
    public Flux<RiskAssessmentEntity> listRiskAssessments(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId
    ) {
        return observabilityService.listRiskAssessments(principal, environmentId);
    }

    @GetMapping("/incidents")
    public Flux<IncidentEntity> listIncidents(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId
    ) {
        return observabilityService.listIncidents(principal, environmentId);
    }

    @PostMapping("/incidents/{id}/resolve")
    public Mono<IncidentEntity> resolveIncident(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @PathVariable UUID id,
            ServerWebExchange exchange
    ) {
        String cid = String.valueOf(exchange.getAttributes().getOrDefault(CorrelationIdWebFilter.CORRELATION_ATTR, ""));
        return observabilityService.resolveIncident(principal, id, cid);
    }

    @GetMapping("/alerts")
    public Flux<AlertEntity> listAlerts(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId
    ) {
        return observabilityService.listAlerts(principal, environmentId);
    }

    @PostMapping("/alerts/{id}/acknowledge")
    public Mono<AlertEntity> acknowledgeAlert(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @PathVariable UUID id,
            ServerWebExchange exchange
    ) {
        String cid = String.valueOf(exchange.getAttributes().getOrDefault(CorrelationIdWebFilter.CORRELATION_ATTR, ""));
        return observabilityService.acknowledgeAlert(principal, id, cid);
    }

    @PostMapping("/alerts/{id}/resolve")
    public Mono<AlertEntity> resolveAlert(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @PathVariable UUID id,
            ServerWebExchange exchange
    ) {
        String cid = String.valueOf(exchange.getAttributes().getOrDefault(CorrelationIdWebFilter.CORRELATION_ATTR, ""));
        return observabilityService.resolveAlert(principal, id, cid);
    }

    @GetMapping("/alert-rules")
    public Flux<AlertRuleEntity> listAlertRules(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @RequestParam(required = false) UUID environmentId
    ) {
        return observabilityService.listAlertRules(principal, environmentId);
    }

    @PostMapping("/alert-rules")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<AlertRuleEntity> createAlertRule(
            @AuthenticationPrincipal GhostMeshPrincipal principal,
            @Valid @RequestBody CreateAlertRuleRequest request
    ) {
        return observabilityService.createAlertRule(principal, request);
    }
}
