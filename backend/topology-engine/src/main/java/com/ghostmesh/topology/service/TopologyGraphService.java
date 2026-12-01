package com.ghostmesh.topology.service;

import com.ghostmesh.common.event.NormalizedTelemetryEvent;
import com.ghostmesh.common.event.TopologyUpdatedEvent;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class TopologyGraphService {

    private final DatabaseClient databaseClient;

    public TopologyGraphService(DatabaseClient databaseClient) {
        this.databaseClient = databaseClient;
    }

    public Optional<TopologyUpdatedEvent> extractEdge(NormalizedTelemetryEvent event) {
        if (event.callerService() == null || event.callerService().isBlank()) {
            return Optional.empty();
        }
        if (event.callerService().equalsIgnoreCase(event.serviceName())) {
            return Optional.empty();
        }
        boolean isError = "2".equals(event.attributes().get("statusCode"))
                || "500".equals(event.attributes().get("status"));
        double latency = "http_server_latency_ms".equals(event.metricName()) ? event.value() : 0.0;
        return Optional.of(new TopologyUpdatedEvent(
                event.callerService(),
                event.serviceName(),
                "HTTP",
                1L,
                latency,
                isError ? 1.0 : 0.0
        ));
    }

    public Mono<Void> upsertEdgeAndServices(UUID orgId, UUID envId, TopologyUpdatedEvent edge, Instant observedAt) {
        Mono<Void> ensureSource = ensureService(orgId, envId, edge.sourceService(), observedAt);
        Mono<Void> ensureTarget = ensureService(orgId, envId, edge.targetService(), observedAt);

        Mono<Void> upsertEdge = databaseClient.sql("""
                INSERT INTO service_dependencies (
                    id, organization_id, environment_id, source_service, target_service,
                    protocol, call_count, avg_latency_ms, error_rate, last_observed_at, created_at, updated_at
                ) VALUES (
                    gen_random_uuid(), :orgId, :envId, :source, :target,
                    :protocol, 1, :latency, :errorRate, :now, :now, :now
                ) ON CONFLICT (organization_id, environment_id, source_service, target_service, protocol)
                DO UPDATE SET
                    call_count = service_dependencies.call_count + 1,
                    avg_latency_ms = (service_dependencies.avg_latency_ms * 0.8) + (EXCLUDED.avg_latency_ms * 0.2),
                    error_rate = (service_dependencies.error_rate * 0.8) + (EXCLUDED.error_rate * 0.2),
                    last_observed_at = EXCLUDED.last_observed_at,
                    updated_at = EXCLUDED.updated_at
                """)
                .bind("orgId", orgId)
                .bind("envId", envId)
                .bind("source", edge.sourceService())
                .bind("target", edge.targetService())
                .bind("protocol", edge.protocol())
                .bind("latency", edge.avgLatencyMs())
                .bind("errorRate", edge.errorRate())
                .bind("now", observedAt)
                .then();

        return ensureSource.then(ensureTarget).then(upsertEdge);
    }

    private Mono<Void> ensureService(UUID orgId, UUID envId, String serviceName, Instant now) {
        return databaseClient.sql("""
                INSERT INTO monitored_services (
                    id, organization_id, environment_id, service_name, display_name,
                    language, health_status, risk_score, last_seen_at, created_at, updated_at
                ) VALUES (
                    gen_random_uuid(), :orgId, :envId, :serviceName, :serviceName,
                    'java', 'HEALTHY', 0.0, :now, :now, :now
                ) ON CONFLICT (organization_id, environment_id, service_name)
                DO UPDATE SET last_seen_at = EXCLUDED.last_seen_at, updated_at = EXCLUDED.updated_at
                """)
                .bind("orgId", orgId)
                .bind("envId", envId)
                .bind("serviceName", serviceName)
                .bind("now", now)
                .then();
    }
}
