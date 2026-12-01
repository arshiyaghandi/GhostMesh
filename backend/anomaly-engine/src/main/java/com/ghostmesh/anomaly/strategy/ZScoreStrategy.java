package com.ghostmesh.anomaly.strategy;

import com.ghostmesh.common.event.TelemetryFeatureEvent;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ZScoreStrategy implements AnomalyDetectionStrategy {

    @Override
    public String strategyName() {
        return "Z_SCORE";
    }

    @Override
    public Optional<AnomalyDetectionResult> evaluate(TelemetryFeatureEvent feature, AnomalyDetectionConfig config) {
        if (feature.sampleCount() < config.getMinSamples() || feature.standardDeviation() <= 1e-9) {
            return Optional.empty();
        }
        double zScore = Math.abs(feature.latestValue() - feature.movingAverage()) / feature.standardDeviation();
        if (zScore >= config.getZScoreThreshold()) {
            String explanation = String.format(
                    "Observed %s=%.2f deviates by z=%.2f (threshold=%.2f) from moving average %.2f (stddev=%.2f)",
                    feature.metricName(), feature.latestValue(), zScore, config.getZScoreThreshold(),
                    feature.movingAverage(), feature.standardDeviation()
            );
            return Optional.of(new AnomalyDetectionResult(
                    strategyName(), feature.latestValue(), feature.movingAverage(), zScore, explanation));
        }
        return Optional.empty();
    }
}
