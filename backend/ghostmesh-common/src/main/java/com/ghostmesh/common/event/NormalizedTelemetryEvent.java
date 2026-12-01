package com.ghostmesh.common.event;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public record NormalizedTelemetryEvent(
        @NotBlank String serviceName,
        @NotBlank String metricName,
        double value,
        String unit,
        Map<String, String> attributes,
        String traceId,
        String spanId,
        String parentSpanId,
        String callerService
) {
    public NormalizedTelemetryEvent {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
        unit = unit == null ? "1" : unit;
    }
}
