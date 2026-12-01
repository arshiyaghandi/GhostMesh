package com.ghostmesh.anomaly.strategy;

import com.ghostmesh.common.event.TelemetryFeatureEvent;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class RollingWindowStrategy implements AnomalyDetectionStrategy {

    @Override
    public String strategyName() {
        return "ROLLING_WINDOW";
    }

    @Override
    public Optional<AnomalyDetectionResult> evaluate(TelemetryFeatureEvent feature, AnomalyDetectionConfig config) {
        if (feature.sampleCount() < config.getMinSamples()) {
            return Optional.empty();
        }
        if (feature.trendSlope() >= config.getTrendSlopeThreshold()) {
            double score = feature.trendSlope() / Math.max(config.getTrendSlopeThreshold(), 1e-6) * 2.5;
            String explanation = String.format(
                    "Sustained upward trend detected on %s (slope=%.2f/sample over %ds window, latest=%.2f)",
                    feature.metricName(), feature.trendSlope(), feature.windowSeconds(), feature.latestValue()
            );
            return Optional.of(new AnomalyDetectionResult(
                    strategyName(), feature.latestValue(), feature.movingAverage(), score, explanation));
        }
        return Optional.empty();
    }
}
