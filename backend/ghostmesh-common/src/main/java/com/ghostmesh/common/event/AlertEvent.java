package com.ghostmesh.common.event;

import com.ghostmesh.common.model.Severity;

import java.util.UUID;

public record AlertEvent(
        UUID alertId,
        UUID ruleId,
        String serviceName,
        Severity severity,
        String status,
        String title,
        String message,
        String fingerprint
) {
}
