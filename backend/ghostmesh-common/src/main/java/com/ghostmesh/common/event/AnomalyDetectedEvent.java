package com.ghostmesh.common.event;

import com.ghostmesh.common.model.Severity;

import java.util.UUID;

public record AnomalyDetectedEvent(
        UUID anomalyId,
        String serviceName,
        String metricName,
        String strategyName,
        double observedValue,
        double baselineValue,
        double deviationScore,
        double riskScore,
        Severity severity,
        String explanation
) {
}
