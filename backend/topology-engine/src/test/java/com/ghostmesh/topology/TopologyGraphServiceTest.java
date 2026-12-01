package com.ghostmesh.topology;

import com.ghostmesh.common.event.NormalizedTelemetryEvent;
import com.ghostmesh.common.event.TopologyUpdatedEvent;
import com.ghostmesh.topology.service.TopologyGraphService;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class TopologyGraphServiceTest {

    @Test
    void extractsDependencyEdgeWhenCallerDiffersFromTarget() {
        TopologyGraphService service = new TopologyGraphService(mock(DatabaseClient.class));
        NormalizedTelemetryEvent ev = new NormalizedTelemetryEvent(
                "payment-service", "http_server_latency_ms", 142.0, "ms",
                Map.of("status", "200"), "trace-1", "span-2", "span-1", "order-service"
        );

        Optional<TopologyUpdatedEvent> edge = service.extractEdge(ev);

        assertThat(edge).isPresent();
        assertThat(edge.get().sourceService()).isEqualTo("order-service");
        assertThat(edge.get().targetService()).isEqualTo("payment-service");
        assertThat(edge.get().avgLatencyMs()).isEqualTo(142.0);
    }

    @Test
    void ignoresSelfCallsOrMissingCaller() {
        TopologyGraphService service = new TopologyGraphService(mock(DatabaseClient.class));
        NormalizedTelemetryEvent ev = new NormalizedTelemetryEvent(
                "account-service", "jvm_memory", 0.5, "ratio",
                Map.of(), null, null, null, null
        );
        assertThat(service.extractEdge(ev)).isEmpty();
    }
}
