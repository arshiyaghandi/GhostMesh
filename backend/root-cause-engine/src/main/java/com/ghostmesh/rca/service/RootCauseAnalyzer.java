package com.ghostmesh.rca.service;

import com.ghostmesh.common.event.IncidentCreatedEvent;
import com.ghostmesh.common.model.Severity;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RootCauseAnalyzer {

    public record ObservedAnomaly(
            String serviceName,
            String metricName,
            double riskScore,
            Severity severity,
            String explanation,
            Instant detectedAt
    ) {}

    public record DependencyEdge(String sourceService, String targetService) {}

    public Optional<IncidentCreatedEvent> analyze(
            List<ObservedAnomaly> anomalies,
            List<DependencyEdge> edges,
            double minRiskForIncident
    ) {
        if (anomalies.isEmpty()) {
            return Optional.empty();
        }

        double peakRisk = anomalies.stream().mapToDouble(ObservedAnomaly::riskScore).max().orElse(0.0);
        if (peakRisk < minRiskForIncident) {
            return Optional.empty();
        }

        Map<String, List<ObservedAnomaly>> byService = anomalies.stream()
                .collect(Collectors.groupingBy(ObservedAnomaly::serviceName));
        Set<String> anomalousServices = byService.keySet();

        Instant earliest = anomalies.stream()
                .map(ObservedAnomaly::detectedAt)
                .min(Instant::compareTo)
                .orElse(Instant.now());

        Map<String, Double> candidateScores = new HashMap<>();
        for (Map.Entry<String, List<ObservedAnomaly>> entry : byService.entrySet()) {
            String svc = entry.getKey();
            List<ObservedAnomaly> svcAnomalies = entry.getValue();

            long distinctMetrics = svcAnomalies.stream().map(ObservedAnomaly::metricName).distinct().count();
            double svcPeakRisk = svcAnomalies.stream().mapToDouble(ObservedAnomaly::riskScore).max().orElse(0.0);
            Instant svcFirst = svcAnomalies.stream().map(ObservedAnomaly::detectedAt).min(Instant::compareTo).orElse(earliest);

            long anomalousCallers = edges.stream()
                    .filter(e -> e.targetService().equals(svc) && anomalousServices.contains(e.sourceService()))
                    .count();
            long anomalousCallees = edges.stream()
                    .filter(e -> e.sourceService().equals(svc) && anomalousServices.contains(e.targetService()))
                    .count();

            double temporalBonus = Math.max(0.0, 20.0 - Math.abs(svcFirst.getEpochSecond() - earliest.getEpochSecond()) * 0.5);
            double score = (svcPeakRisk * 0.5)
                    + (distinctMetrics * 15.0)
                    + (anomalousCallers * 25.0)
                    - (anomalousCallees * 10.0)
                    + temporalBonus;

            candidateScores.put(svc, Math.max(1.0, score));
        }

        String primaryRootCause = candidateScores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(anomalies.get(0).serviceName());

        double topScore = candidateScores.getOrDefault(primaryRootCause, 50.0);
        double totalScore = candidateScores.values().stream().mapToDouble(Double::doubleValue).sum();
        double confidence = totalScore > 0 ? Math.min(98.0, Math.max(45.0, (topScore / totalScore) * 100.0 + 15.0)) : 50.0;

        Severity maxSeverity = anomalies.stream()
                .map(ObservedAnomaly::severity)
                .max(Comparator.comparingInt(Enum::ordinal))
                .orElse(Severity.WARNING);

        List<String> affected = anomalousServices.stream().sorted().toList();
        List<String> evidence = buildEvidence(primaryRootCause, byService, edges);
        List<String> actions = buildRecommendedActions(primaryRootCause, byService.getOrDefault(primaryRootCause, List.of()));

        String title = "Degradation & Risk Surge Originating in " + primaryRootCause;
        String summary = String.format(
                "Correlated %d anomalous signal(s) across %d service(s). Graph and temporal analysis rank '%s' as the most likely primary source (confidence %.1f%%).",
                anomalies.size(), affected.size(), primaryRootCause, confidence
        );

        return Optional.of(new IncidentCreatedEvent(
                UUID.randomUUID(),
                title,
                summary,
                maxSeverity,
                primaryRootCause,
                Math.round(confidence * 10.0) / 10.0,
                affected,
                evidence,
                actions
        ));
    }

    private List<String> buildEvidence(
            String rootCause,
            Map<String, List<ObservedAnomaly>> byService,
            List<DependencyEdge> edges
    ) {
        List<String> evidence = new ArrayList<>();
        for (ObservedAnomaly a : byService.getOrDefault(rootCause, List.of())) {
            evidence.add("[" + rootCause + "] " + a.explanation());
        }
        edges.stream()
                .filter(e -> e.targetService().equals(rootCause) && byService.containsKey(e.sourceService()))
                .forEach(e -> evidence.add("Upstream caller '" + e.sourceService() + "' depends on '" + rootCause + "' and also shows elevated anomalies."));
        return evidence.stream().distinct().limit(8).toList();
    }

    private List<String> buildRecommendedActions(String rootCause, List<ObservedAnomaly> rootAnomalies) {
        Set<String> actions = new LinkedHashSet<>();
        for (ObservedAnomaly a : rootAnomalies) {
            String metric = a.metricName().toLowerCase(Locale.ROOT);
            if (metric.contains("db") || metric.contains("pool")) {
                actions.add("Inspect database connection pool saturation, active locks, and slow queries on " + rootCause + ".");
            } else if (metric.contains("memory") || metric.contains("jvm")) {
                actions.add("Inspect JVM heap usage, GC pause duration, and recent allocations on " + rootCause + ".");
            } else if (metric.contains("kafka") || metric.contains("lag")) {
                actions.add("Check Kafka consumer group lag and partition processing throughput for " + rootCause + ".");
            } else if (metric.contains("error")) {
                actions.add("Inspect recent error logs and downstream HTTP 5xx responses on " + rootCause + ".");
            } else {
                actions.add("Inspect latency traces in Jaeger and thread/event-loop saturation on " + rootCause + ".");
            }
        }
        if (actions.isEmpty()) {
            actions.add("Review distributed traces and recent deployments for " + rootCause + ".");
        }
        return List.copyOf(actions);
    }
}
