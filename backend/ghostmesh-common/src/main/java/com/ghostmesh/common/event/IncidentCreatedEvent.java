package com.ghostmesh.common.event;

import com.ghostmesh.common.model.Severity;

import java.util.List;
import java.util.UUID;

public record IncidentCreatedEvent(
        UUID incidentId,
        String title,
        String summary,
        Severity severity,
        String primaryRootCauseService,
        double confidenceScore,
        List<String> affectedServices,
        List<String> evidence,
        List<String> recommendedActions
) {
    public IncidentCreatedEvent {
        affectedServices = affectedServices == null ? List.of() : List.copyOf(affectedServices);
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        recommendedActions = recommendedActions == null ? List.of() : List.copyOf(recommendedActions);
    }
}
