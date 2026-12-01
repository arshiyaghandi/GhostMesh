package com.ghostmesh.anomaly.service;

import com.ghostmesh.anomaly.strategy.AnomalyDetectionConfig;
import com.ghostmesh.anomaly.strategy.AnomalyDetectionResult;
import com.ghostmesh.anomaly.strategy.AnomalyDetectionStrategy;
import com.ghostmesh.common.event.AnomalyDetectedEvent;
import com.ghostmesh.common.event.TelemetryFeatureEvent;
import com.ghostmesh.common.model.Severity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class RiskScoringService {

    private final List<AnomalyDetectionStrategy> strategies;
    private final AnomalyDetectionConfig config;

    public RiskScoringService(List<AnomalyDetectionStrategy> strategies, AnomalyDetectionConfig config) {
        this.strategies = strategies;
        this.config = config;
    }

    public List<AnomalyDetectedEvent> evaluateFeature(TelemetryFeatureEvent feature) {
        List<AnomalyDetectionResult> hits = strategies.stream()
                .map(s -> s.evaluate(feature, config))
                .flatMap(java.util.Optional::stream)
                .toList();

        if (hits.isEmpty()) {
            return List.of();
        }

        double maxDeviation = hits.stream().mapToDouble(AnomalyDetectionResult::deviationScore).max().orElse(1.0);
        // Combine deviation magnitude and multi-strategy agreement into a 0..100 risk score
        double riskScore = Math.min(100.0, maxDeviation * 18.0 + (hits.size() - 1) * 12.0);
        Severity severity = riskScore >= 80.0 ? Severity.CRITICAL
                : (riskScore >= 55.0 ? Severity.WARNING : Severity.INFO);

        return hits.stream()
                .map(hit -> new AnomalyDetectedEvent(
                        UUID.randomUUID(),
                        feature.serviceName(),
                        feature.metricName(),
                        hit.strategyName(),
                        hit.observedValue(),
                        hit.baselineValue(),
                        hit.deviationScore(),
                        riskScore,
                        severity,
                        hit.explanation()
                ))
                .toList();
    }
}
