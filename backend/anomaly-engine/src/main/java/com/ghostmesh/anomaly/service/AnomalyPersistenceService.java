package com.ghostmesh.anomaly.service;

import com.ghostmesh.common.event.AnomalyDetectedEvent;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

@Service
public class AnomalyPersistenceService {

    private final DatabaseClient databaseClient;

    public AnomalyPersistenceService(DatabaseClient databaseClient) {
        this.databaseClient = databaseClient;
    }

    public Mono<Void> persistAnomaly(UUID orgId, UUID envId, AnomalyDetectedEvent event, Instant detectedAt) {
        String healthStatus = event.riskScore() >= 80.0 ? "CRITICAL"
                : (event.riskScore() >= 55.0 ? "DEGRADED" : "HEALTHY");

        Mono<Void> insertAnomaly = databaseClient.sql("""
                INSERT INTO anomalies (
                    id, organization_id, environment_id, service_name, metric_name,
                    strategy_name, observed_value, baseline_value, deviation_score,
                    risk_score, severity, explanation, detected_at
                ) VALUES (
                    :id, :orgId, :envId, :serviceName, :metricName,
                    :strategyName, :observedValue, :baselineValue, :deviationScore,
                    :riskScore, :severity, :explanation, :detectedAt
                ) ON CONFLICT (id) DO NOTHING
                """)
                .bind("id", event.anomalyId())
                .bind("orgId", orgId)
                .bind("envId", envId)
                .bind("serviceName", event.serviceName())
                .bind("metricName", event.metricName())
                .bind("strategyName", event.strategyName())
                .bind("observedValue", event.observedValue())
                .bind("baselineValue", event.baselineValue())
                .bind("deviationScore", event.deviationScore())
                .bind("riskScore", event.riskScore())
                .bind("severity", event.severity().name())
                .bind("explanation", event.explanation())
                .bind("detectedAt", detectedAt)
                .then();

        Mono<Void> upsertService = databaseClient.sql("""
                INSERT INTO monitored_services (
                    id, organization_id, environment_id, service_name, display_name,
                    language, health_status, risk_score, last_seen_at, created_at, updated_at
                ) VALUES (
                    gen_random_uuid(), :orgId, :envId, :serviceName, :serviceName,
                    'java', :healthStatus, :riskScore, :now, :now, :now
                ) ON CONFLICT (organization_id, environment_id, service_name) DO UPDATE SET
                    health_status = EXCLUDED.health_status,
                    risk_score = GREATEST(monitored_services.risk_score * 0.5, EXCLUDED.risk_score),
                    last_seen_at = EXCLUDED.last_seen_at,
                    updated_at = EXCLUDED.updated_at
                """)
                .bind("orgId", orgId)
                .bind("envId", envId)
                .bind("serviceName", event.serviceName())
                .bind("healthStatus", healthStatus)
                .bind("riskScore", event.riskScore())
                .bind("now", detectedAt)
                .then();

        Mono<Void> insertRisk = databaseClient.sql("""
                INSERT INTO risk_assessments (
                    id, organization_id, environment_id, service_name,
                    risk_score, risk_level, contributing_signals, summary, assessed_at
                ) VALUES (
                    gen_random_uuid(), :orgId, :envId, :serviceName,
                    :riskScore, :riskLevel, :signals, :summary, :assessedAt
                )
                """)
                .bind("orgId", orgId)
                .bind("envId", envId)
                .bind("serviceName", event.serviceName())
                .bind("riskScore", event.riskScore())
                .bind("riskLevel", event.severity().name())
                .bind("signals", event.metricName() + " (" + event.strategyName() + ")")
                .bind("summary", event.explanation())
                .bind("assessedAt", detectedAt)
                .then();

        return insertAnomaly.then(upsertService).then(insertRisk);
    }
}
