package com.ghostmesh.ingestion;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.common.event.NormalizedTelemetryEvent;
import com.ghostmesh.ingestion.service.TelemetryNormalizationService;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderResult;
import reactor.test.StepVerifier;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TelemetryNormalizationServiceTest {

    @SuppressWarnings("unchecked")
    @Test
    void normalizesServiceNameAndPublishesToKafka() {
        KafkaSender<String, String> sender = mock(KafkaSender.class);
        SenderResult<Object> result = mock(SenderResult.class);
        doReturn(Flux.just(result)).when(sender).send(any());

        TelemetryNormalizationService service = new TelemetryNormalizationService(
                sender,
                new ObjectMapper().findAndRegisterModules(),
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                UUID.fromString("00000000-0000-0000-0000-000000000002")
        );

        NormalizedTelemetryEvent event = new NormalizedTelemetryEvent(
                " Payment Service ", "http_server_latency_ms", 125.4, "ms",
                Map.of("status", "200"), "trace-1", "span-1", null, "Order Service"
        );

        StepVerifier.create(service.ingestNormalizedEvent(null, null, "corr-1", event))
                .verifyComplete();

        verify(sender, times(1)).send(any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void routesInvalidNaNMetricToDlq() {
        KafkaSender<String, String> sender = mock(KafkaSender.class);
        SenderResult<Object> result = mock(SenderResult.class);
        doReturn(Flux.just(result)).when(sender).send(any());

        TelemetryNormalizationService service = new TelemetryNormalizationService(
                sender,
                new ObjectMapper().findAndRegisterModules(),
                UUID.randomUUID(),
                UUID.randomUUID()
        );

        NormalizedTelemetryEvent invalid = new NormalizedTelemetryEvent(
                "payment-service", "http_server_latency_ms", Double.NaN, "ms",
                Map.of(), null, null, null, null
        );

        StepVerifier.create(service.ingestNormalizedEvent(null, null, "corr-2", invalid))
                .verifyComplete();

        verify(sender, times(1)).send(any());
    }

    @SuppressWarnings("unchecked")
    @Test
    void parsesOtlpMetricsJson() throws Exception {
        KafkaSender<String, String> sender = mock(KafkaSender.class);
        SenderResult<Object> result = mock(SenderResult.class);
        doReturn(Flux.just(result)).when(sender).send(any());

        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        TelemetryNormalizationService service = new TelemetryNormalizationService(
                sender, mapper, UUID.randomUUID(), UUID.randomUUID());

        String otlpJson = """
                {
                  "resourceMetrics": [{
                    "resource": {
                      "attributes": [{"key": "service.name", "value": {"stringValue": "payment-service"}}]
                    },
                    "scopeMetrics": [{
                      "metrics": [{
                        "name": "jvm.memory.used",
                        "unit": "bytes",
                        "gauge": { "dataPoints": [{"asDouble": 256000000}] }
                      }]
                    }]
                  }]
                }
                """;
        JsonNode root = mapper.readTree(otlpJson);

        StepVerifier.create(service.ingestOtlpMetricsJson(root, "corr-3"))
                .assertNext(count -> assertThat(count).isEqualTo(1))
                .verifyComplete();
    }
}
