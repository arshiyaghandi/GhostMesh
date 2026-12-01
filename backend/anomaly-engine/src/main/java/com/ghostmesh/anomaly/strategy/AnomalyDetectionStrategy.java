package com.ghostmesh.anomaly.strategy;

import com.ghostmesh.common.event.TelemetryFeatureEvent;

import java.util.Optional;

public interface AnomalyDetectionStrategy {

    String strategyName();

    Optional<AnomalyDetectionResult> evaluate(TelemetryFeatureEvent feature, AnomalyDetectionConfig config);
}
