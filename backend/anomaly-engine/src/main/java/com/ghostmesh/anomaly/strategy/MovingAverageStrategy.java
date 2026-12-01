package com.ghostmesh.anomaly.strategy;

import com.ghostmesh.common.event.TelemetryFeatureEvent;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class MovingAverageStrategy implements AnomalyDetectionStrategy {

    @Override
    public String strategyName() {
        return "MOVING_AVERAGE";
    }

    @Override
    public Optional<AnomalyDetectionResult> evaluate(TelemetryFeatureEvent feature, AnomalyDetectionConfig config) {
        if (feature.sampleCount() < config.getMinSamples()) {
            return Optional.empty();
        }
        double baseline = Math.max(Math.abs(feature.movingAverage()), 1e-6);
        double ratio = Math.abs(feature.latestValue() - feature.movingAverage()) / baseline;
        if (ratio >= config.getMovingAvgDeviationRatio()) {
            String explanation = String.format(
                    "Observed %s=%.2f shifted by %.1f%% from moving average %.2f",
                    feature.metricName(), feature.latestValue(), ratio * 100.0, feature.movingAverage()
            );
            return Optional.of(new AnomalyDetectionResult(
                    strategyName(), feature.latestValue(), feature.movingAverage(), ratio * 3.0, explanation));
        }
        return Optional.empty();
    }
}
