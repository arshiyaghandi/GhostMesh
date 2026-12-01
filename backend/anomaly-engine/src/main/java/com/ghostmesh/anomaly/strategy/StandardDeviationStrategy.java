package com.ghostmesh.anomaly.strategy;

import com.ghostmesh.common.event.TelemetryFeatureEvent;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class StandardDeviationStrategy implements AnomalyDetectionStrategy {

    @Override
    public String strategyName() {
        return "STANDARD_DEVIATION";
    }

    @Override
    public Optional<AnomalyDetectionResult> evaluate(TelemetryFeatureEvent feature, AnomalyDetectionConfig config) {
        if (feature.sampleCount() < config.getMinSamples()) {
            return Optional.empty();
        }
        double baseline = Math.max(Math.abs(feature.movingAverage()), 1e-6);
        double cv = feature.standardDeviation() / baseline;
        if (cv >= config.getStdDevCvThreshold()) {
            String explanation = String.format(
                    "High metric volatility on %s: coefficient of variation %.2f (stddev=%.2f, mean=%.2f)",
                    feature.metricName(), cv, feature.standardDeviation(), feature.movingAverage()
            );
            return Optional.of(new AnomalyDetectionResult(
                    strategyName(), feature.standardDeviation(), feature.movingAverage(), cv * 5.0, explanation));
        }
        return Optional.empty();
    }
}
