package com.ghostmesh.common.event;

public record TopologyUpdatedEvent(
        String sourceService,
        String targetService,
        String protocol,
        long callCount,
        double avgLatencyMs,
        double errorRate
) {
}
