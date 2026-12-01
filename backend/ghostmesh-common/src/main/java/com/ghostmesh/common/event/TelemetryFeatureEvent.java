package com.ghostmesh.common.event;

public record TelemetryFeatureEvent(
        String serviceName,
        String metricName,
        long windowSeconds,
        long sampleCount,
        double latestValue,
        double movingAverage,
        double standardDeviation,
        double ewma,
        double min,
        double max,
        double trendSlope
) {
}
