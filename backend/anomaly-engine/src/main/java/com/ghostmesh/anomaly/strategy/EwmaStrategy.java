package com.ghostmesh.anomaly.strategy;

import com.ghostmesh.common.event.TelemetryFeatureEvent;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class EwmaStrategy implements AnomalyDetectionStrategy {

    @Override
    public String strategyName() {
        return "EWMA";
    }

    @Override
    public Optional<AnomalyDetectionResult> evaluate(TelemetryFeatureEvent feature, AnomalyDetectionConfig config) {
        if (feature.sampleCount() < config.getMinSamples()) {
            return Optional.empty();
        }
        double baseline = Math.max(Math.abs(feature.ewma()), 1e-6);
        double ratio = Math.abs(feature.latestValue() - feature.ewma()) / baseline;
        if (ratio >= config.getEwmaDeviationRatio()) {
            String explanation = String.format(
                    "Observed %s=%.2f diverged by %.1f%% from EWMA baseline %.2f",
                    feature.metricName(), feature.latestValue(), ratio * 100.0, feature.ewma()
            );
            return Optional.of(new AnomalyDetectionResult(
                    strategyName(), feature.latestValue(), feature.ewma(), ratio * 3.5, explanation));
        }
        return Optional.empty();
    }
}
