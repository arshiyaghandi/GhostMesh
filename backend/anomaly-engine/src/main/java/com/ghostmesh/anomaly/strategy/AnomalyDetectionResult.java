package com.ghostmesh.anomaly.strategy;

public record AnomalyDetectionResult(
        String strategyName,
        double observedValue,
        double baselineValue,
        double deviationScore,
        String explanation
) {
}
