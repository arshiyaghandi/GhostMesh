package com.ghostmesh.rca;

import com.ghostmesh.common.event.IncidentCreatedEvent;
import com.ghostmesh.common.model.Severity;
import com.ghostmesh.rca.service.RootCauseAnalyzer;
import com.ghostmesh.rca.service.RootCauseAnalyzer.DependencyEdge;
import com.ghostmesh.rca.service.RootCauseAnalyzer.ObservedAnomaly;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class RootCauseAnalyzerTest {

    @Test
    void ranksDownstreamMultiSignalOriginAboveUpstreamCaller() {
        RootCauseAnalyzer analyzer = new RootCauseAnalyzer();
        Instant t0 = Instant.parse("2026-12-01T12:00:00Z");

        List<ObservedAnomaly> anomalies = List.of(
                new ObservedAnomaly("payment-service", "db_pool_utilization", 82.0, Severity.CRITICAL,
                        "DB pool at 96%", t0),
                new ObservedAnomaly("payment-service", "http_server_latency_ms", 78.0, Severity.WARNING,
                        "Latency spiked to 950ms", t0.plusSeconds(2)),
                new ObservedAnomaly("order-service", "http_server_latency_ms", 72.0, Severity.WARNING,
                        "Upstream latency spiked to 990ms", t0.plusSeconds(5))
        );

        List<DependencyEdge> edges = List.of(
                new DependencyEdge("order-service", "payment-service"),
                new DependencyEdge("payment-service", "account-service")
        );

        Optional<IncidentCreatedEvent> result = analyzer.analyze(anomalies, edges, 60.0);

        assertThat(result).isPresent();
        IncidentCreatedEvent incident = result.get();
        assertThat(incident.primaryRootCauseService()).isEqualTo("payment-service");
        assertThat(incident.affectedServices()).containsExactly("order-service", "payment-service");
        assertThat(incident.evidence()).isNotEmpty();
        assertThat(incident.recommendedActions()).isNotEmpty();
    }
}
