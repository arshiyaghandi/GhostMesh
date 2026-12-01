package com.ghostmesh.api.application.service;

import com.ghostmesh.api.application.dto.ApiDtos.*;
import com.ghostmesh.api.infrastructure.persistence.entity.*;
import com.ghostmesh.api.infrastructure.persistence.repository.*;
import com.ghostmesh.api.infrastructure.security.GhostMeshPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ObservabilityService {

    public static final UUID DEFAULT_ENV_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private final OrganizationRepository organizationRepository;
    private final EnvironmentRepository environmentRepository;
    private final MonitoredServiceRepository serviceRepository;
    private final ServiceDependencyRepository dependencyRepository;
    private final AnomalyRepository anomalyRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final IncidentRepository incidentRepository;
    private final AlertRepository alertRepository;
    private final AlertRuleRepository alertRuleRepository;
    private final AuditLogRepository auditLogRepository;

    public ObservabilityService(
            OrganizationRepository organizationRepository,
            EnvironmentRepository environmentRepository,
            MonitoredServiceRepository serviceRepository,
            ServiceDependencyRepository dependencyRepository,
            AnomalyRepository anomalyRepository,
            RiskAssessmentRepository riskAssessmentRepository,
            IncidentRepository incidentRepository,
            AlertRepository alertRepository,
            AlertRuleRepository alertRuleRepository,
            AuditLogRepository auditLogRepository
    ) {
        this.organizationRepository = organizationRepository;
        this.environmentRepository = environmentRepository;
        this.serviceRepository = serviceRepository;
        this.dependencyRepository = dependencyRepository;
        this.anomalyRepository = anomalyRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.incidentRepository = incidentRepository;
        this.alertRepository = alertRepository;
        this.alertRuleRepository = alertRuleRepository;
        this.auditLogRepository = auditLogRepository;
    }

    public Flux<EnvironmentEntity> listEnvironments(GhostMeshPrincipal principal) {
        return environmentRepository.findByOrganizationId(principal.organizationId());
    }

    public Mono<EnvironmentEntity> createEnvironment(GhostMeshPrincipal principal, CreateEnvironmentRequest req) {
        Instant now = Instant.now();
        return environmentRepository.save(new EnvironmentEntity(
                null, principal.organizationId(), req.name(), req.slug().toLowerCase(), now, now));
    }

    public Mono<OrganizationEntity> getOrganization(GhostMeshPrincipal principal) {
        return organizationRepository.findById(principal.organizationId());
    }

    public Flux<MonitoredServiceEntity> listServices(GhostMeshPrincipal principal, UUID environmentId) {
        UUID envId = resolveEnv(environmentId);
        return serviceRepository.findByOrganizationIdAndEnvironmentId(principal.organizationId(), envId);
    }

    public Mono<MonitoredServiceEntity> registerService(
            GhostMeshPrincipal principal, RegisterServiceRequest req, String correlationId
    ) {
        UUID orgId = principal.organizationId();
        UUID envId = resolveEnv(req.environmentId());
        Instant now = Instant.now();

        return serviceRepository.findByOrganizationIdAndEnvironmentIdAndServiceName(orgId, envId, req.serviceName())
                .flatMap(existing -> {
                    MonitoredServiceEntity updated = new MonitoredServiceEntity(
                            existing.id(), orgId, envId, existing.serviceName(),
                            req.displayName(),
                            req.language() != null ? req.language() : existing.language(),
                            req.ownerTeam() != null ? req.ownerTeam() : existing.ownerTeam(),
                            existing.healthStatus(), existing.riskScore(),
                            now, existing.createdAt(), now
                    );
                    return serviceRepository.save(updated);
                })
                .switchIfEmpty(Mono.defer(() -> serviceRepository.save(new MonitoredServiceEntity(
                        null, orgId, envId, req.serviceName(), req.displayName(),
                        req.language() != null ? req.language() : "java",
                        req.ownerTeam(), "HEALTHY", 0.0, now, now, now
                ))))
                .flatMap(saved -> audit(orgId, principal.email(), "REGISTER_SERVICE", "SERVICE", saved.serviceName(), correlationId)
                        .thenReturn(saved));
    }

    public Mono<TopologyGraphDto> getTopologyGraph(GhostMeshPrincipal principal, UUID environmentId) {
        UUID orgId = principal.organizationId();
        UUID envId = resolveEnv(environmentId);

        Mono<List<TopologyNodeDto>> nodesMono = serviceRepository
                .findByOrganizationIdAndEnvironmentId(orgId, envId)
                .map(s -> new TopologyNodeDto(
                        s.serviceName(), s.displayName(), s.healthStatus(), s.riskScore(), s.language()))
                .collectList();

        Mono<List<TopologyEdgeDto>> edgesMono = dependencyRepository
                .findByOrganizationIdAndEnvironmentId(orgId, envId)
                .map(e -> new TopologyEdgeDto(
                        e.sourceService() + "->" + e.targetService(),
                        e.sourceService(), e.targetService(),
                        e.protocol(), e.callCount(), e.avgLatencyMs(), e.errorRate()))
                .collectList();

        return Mono.zip(nodesMono, edgesMono)
                .map(t -> new TopologyGraphDto(t.getT1(), t.getT2()));
    }

    public Flux<AnomalyEntity> listAnomalies(GhostMeshPrincipal principal, UUID environmentId, String serviceName) {
        UUID envId = resolveEnv(environmentId);
        if (serviceName != null && !serviceName.isBlank()) {
            return anomalyRepository.findTop50ByOrganizationIdAndEnvironmentIdAndServiceNameOrderByDetectedAtDesc(
                    principal.organizationId(), envId, serviceName);
        }
        return anomalyRepository.findTop100ByOrganizationIdAndEnvironmentIdOrderByDetectedAtDesc(
                principal.organizationId(), envId);
    }

    public Flux<RiskAssessmentEntity> listRiskAssessments(GhostMeshPrincipal principal, UUID environmentId) {
        return riskAssessmentRepository.findTop50ByOrganizationIdAndEnvironmentIdOrderByAssessedAtDesc(
                principal.organizationId(), resolveEnv(environmentId));
    }

    public Flux<IncidentEntity> listIncidents(GhostMeshPrincipal principal, UUID environmentId) {
        return incidentRepository.findTop50ByOrganizationIdAndEnvironmentIdOrderByCreatedAtDesc(
                principal.organizationId(), resolveEnv(environmentId));
    }

    public Mono<IncidentEntity> resolveIncident(GhostMeshPrincipal principal, UUID incidentId, String correlationId) {
        return incidentRepository.findByIdAndOrganizationId(incidentId, principal.organizationId())
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found")))
                .flatMap(inc -> incidentRepository.save(new IncidentEntity(
                        inc.id(), inc.organizationId(), inc.environmentId(),
                        inc.title(), inc.summary(), inc.severity(), "RESOLVED",
                        inc.primaryRootCauseService(), inc.confidenceScore(),
                        inc.affectedServices(), inc.evidence(), inc.recommendedActions(),
                        inc.createdAt(), Instant.now()
                )))
                .flatMap(saved -> audit(principal.organizationId(), principal.email(),
                        "RESOLVE_INCIDENT", "INCIDENT", saved.id().toString(), correlationId)
                        .thenReturn(saved));
    }

    public Flux<AlertEntity> listAlerts(GhostMeshPrincipal principal, UUID environmentId) {
        return alertRepository.findTop100ByOrganizationIdAndEnvironmentIdOrderByCreatedAtDesc(
                principal.organizationId(), resolveEnv(environmentId));
    }

    public Mono<AlertEntity> acknowledgeAlert(GhostMeshPrincipal principal, UUID alertId, String correlationId) {
        return alertRepository.findByIdAndOrganizationId(alertId, principal.organizationId())
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found")))
                .flatMap(a -> alertRepository.save(new AlertEntity(
                        a.id(), a.organizationId(), a.environmentId(), a.ruleId(),
                        a.serviceName(), a.severity(), "ACKNOWLEDGED",
                        a.title(), a.message(), a.fingerprint(),
                        a.createdAt(), Instant.now(), a.resolvedAt()
                )))
                .flatMap(saved -> audit(principal.organizationId(), principal.email(),
                        "ACKNOWLEDGE_ALERT", "ALERT", saved.id().toString(), correlationId)
                        .thenReturn(saved));
    }

    public Mono<AlertEntity> resolveAlert(GhostMeshPrincipal principal, UUID alertId, String correlationId) {
        return alertRepository.findByIdAndOrganizationId(alertId, principal.organizationId())
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Alert not found")))
                .flatMap(a -> alertRepository.save(new AlertEntity(
                        a.id(), a.organizationId(), a.environmentId(), a.ruleId(),
                        a.serviceName(), a.severity(), "RESOLVED",
                        a.title(), a.message(), a.fingerprint(),
                        a.createdAt(), a.acknowledgedAt(), Instant.now()
                )))
                .flatMap(saved -> audit(principal.organizationId(), principal.email(),
                        "RESOLVE_ALERT", "ALERT", saved.id().toString(), correlationId)
                        .thenReturn(saved));
    }

    public Flux<AlertRuleEntity> listAlertRules(GhostMeshPrincipal principal, UUID environmentId) {
        return alertRuleRepository.findByOrganizationIdAndEnvironmentId(
                principal.organizationId(), resolveEnv(environmentId));
    }

    public Mono<AlertRuleEntity> createAlertRule(GhostMeshPrincipal principal, CreateAlertRuleRequest req) {
        Instant now = Instant.now();
        return alertRuleRepository.save(new AlertRuleEntity(
                null, principal.organizationId(), resolveEnv(req.environmentId()),
                req.name(), req.servicePattern(), req.metricName(),
                req.minRiskScore(), req.severity().toUpperCase(),
                req.cooldownSeconds(), true, now, now
        ));
    }

    public Mono<DashboardSummary> getDashboardSummary(GhostMeshPrincipal principal, UUID environmentId) {
        UUID orgId = principal.organizationId();
        UUID envId = resolveEnv(environmentId);

        Mono<List<MonitoredServiceEntity>> servicesMono = serviceRepository
                .findByOrganizationIdAndEnvironmentId(orgId, envId).collectList();
        Mono<Long> openAlertsMono = alertRepository
                .findTop100ByOrganizationIdAndEnvironmentIdOrderByCreatedAtDesc(orgId, envId)
                .filter(a -> !"RESOLVED".equalsIgnoreCase(a.status()))
                .count();
        Mono<Long> openIncidentsMono = incidentRepository
                .findTop50ByOrganizationIdAndEnvironmentIdOrderByCreatedAtDesc(orgId, envId)
                .filter(i -> !"RESOLVED".equalsIgnoreCase(i.status()))
                .count();
        Mono<Long> anomaliesMono = anomalyRepository
                .findTop100ByOrganizationIdAndEnvironmentIdOrderByDetectedAtDesc(orgId, envId)
                .count();

        return Mono.zip(servicesMono, openAlertsMono, openIncidentsMono, anomaliesMono)
                .map(t -> {
                    List<MonitoredServiceEntity> services = t.getT1();
                    long degraded = services.stream()
                            .filter(s -> !"HEALTHY".equalsIgnoreCase(s.healthStatus()))
                            .count();
                    double maxRisk = services.stream()
                            .mapToDouble(MonitoredServiceEntity::riskScore)
                            .max()
                            .orElse(0.0);
                    return new DashboardSummary(
                            services.size(),
                            degraded,
                            t.getT2(),
                            t.getT3(),
                            t.getT4(),
                            maxRisk,
                            Instant.now()
                    );
                });
    }

    private UUID resolveEnv(UUID environmentId) {
        return environmentId != null ? environmentId : DEFAULT_ENV_ID;
    }

    private Mono<AuditLogEntity> audit(
            UUID orgId, String actor, String action, String resourceType, String resourceId, String correlationId
    ) {
        return auditLogRepository.save(new AuditLogEntity(
                null, orgId, actor, action, resourceType, resourceId, correlationId, Instant.now()
        ));
    }
}
