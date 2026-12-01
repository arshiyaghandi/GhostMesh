package com.ghostmesh.api.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ApiDtos {
    private ApiDtos() {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record RegisterRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            @NotBlank String fullName,
            UUID organizationId
    ) {}

    public record AuthResponse(
            String accessToken,
            String tokenType,
            long expiresInSeconds,
            UUID userId,
            UUID organizationId,
            String email,
            String role
    ) {}

    public record CreateOrganizationRequest(@NotBlank String name, @NotBlank String slug) {}

    public record CreateEnvironmentRequest(@NotBlank String name, @NotBlank String slug) {}

    public record RegisterServiceRequest(
            @NotNull UUID environmentId,
            @NotBlank String serviceName,
            @NotBlank String displayName,
            String language,
            String ownerTeam
    ) {}

    public record CreateAlertRuleRequest(
            @NotNull UUID environmentId,
            @NotBlank String name,
            @NotBlank String servicePattern,
            @NotBlank String metricName,
            double minRiskScore,
            @NotBlank String severity,
            int cooldownSeconds
    ) {}

    public record DashboardSummary(
            long totalServices,
            long degradedServices,
            long openAlerts,
            long openIncidents,
            long recentAnomalies,
            double maxRiskScore,
            Instant generatedAt
    ) {}

    public record TopologyGraphDto(
            List<TopologyNodeDto> nodes,
            List<TopologyEdgeDto> edges
    ) {}

    public record TopologyNodeDto(
            String id,
            String label,
            String healthStatus,
            double riskScore,
            String language
    ) {}

    public record TopologyEdgeDto(
            String id,
            String source,
            String target,
            String protocol,
            long callCount,
            double avgLatencyMs,
            double errorRate
    ) {}
}
