package com.ghostmesh.alert.service;

import com.ghostmesh.common.event.AlertEvent;
import com.ghostmesh.common.event.AnomalyDetectedEvent;
import com.ghostmesh.common.model.Severity;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class AlertRuleEvaluator {

    public record AlertRule(
            UUID id,
            String name,
            String servicePattern,
            String metricName,
            double minRiskScore,
            Severity severity,
            int cooldownSeconds
    ) {}

    public Optional<AlertEvent> evaluate(AnomalyDetectedEvent anomaly, AlertRule rule) {
        if (!matchesService(anomaly.serviceName(), rule.servicePattern())) {
            return Optional.empty();
        }
        if (!"*".equals(rule.metricName()) && !rule.metricName().equalsIgnoreCase(anomaly.metricName())) {
            return Optional.empty();
        }
        if (anomaly.riskScore() < rule.minRiskScore()) {
            return Optional.empty();
        }

        Severity effectiveSeverity = anomaly.severity().ordinal() > rule.severity().ordinal()
                ? anomaly.severity()
                : rule.severity();

        String fingerprint = rule.id() + ":" + anomaly.serviceName() + ":" + anomaly.metricName();
        String title = String.format("[%s] %s on %s", effectiveSeverity, rule.name(), anomaly.serviceName());
        String message = String.format(
                "%s (risk=%.1f, strategy=%s). %s",
                anomaly.metricName(), anomaly.riskScore(), anomaly.strategyName(), anomaly.explanation()
        );

        return Optional.of(new AlertEvent(
                UUID.randomUUID(),
                rule.id(),
                anomaly.serviceName(),
                effectiveSeverity,
                "OPEN",
                title,
                message,
                fingerprint
        ));
    }

    private boolean matchesService(String serviceName, String pattern) {
        if (pattern == null || pattern.isBlank() || "*".equals(pattern)) {
            return true;
        }
        if (pattern.endsWith("*")) {
            return serviceName.startsWith(pattern.substring(0, pattern.length() - 1));
        }
        return serviceName.equalsIgnoreCase(pattern);
    }
}
