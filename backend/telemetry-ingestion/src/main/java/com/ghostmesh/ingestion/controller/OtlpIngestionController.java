package com.ghostmesh.ingestion.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.ghostmesh.common.event.NormalizedTelemetryEvent;
import com.ghostmesh.ingestion.service.TelemetryNormalizationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class OtlpIngestionController {

    private final TelemetryNormalizationService normalizationService;

    public OtlpIngestionController(TelemetryNormalizationService normalizationService) {
        this.normalizationService = normalizationService;
    }

    public record TelemetryBatchRequest(
            UUID organizationId,
            UUID environmentId,
            @NotEmpty List<@Valid NormalizedTelemetryEvent> events
    ) {}

    @PostMapping("/telemetry/events")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<Map<String, Object>> ingestBatch(
            @Valid @RequestBody TelemetryBatchRequest request,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId
    ) {
        String cid = correlationId != null ? correlationId : UUID.randomUUID().toString();
        return Flux.fromIterable(request.events())
                .flatMap(ev -> normalizationService.ingestNormalizedEvent(
                        request.organizationId(), request.environmentId(), cid, ev))
                .then(Mono.just(Map.of(
                        "accepted", request.events().size(),
                        "correlationId", cid
                )));
    }

    @PostMapping("/otlp/v1/metrics")
    @ResponseStatus(HttpStatus.OK)
    public Mono<Map<String, Object>> ingestOtlpMetrics(
            @RequestBody JsonNode payload,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId
    ) {
        String cid = correlationId != null ? correlationId : UUID.randomUUID().toString();
        return normalizationService.ingestOtlpMetricsJson(payload, cid)
                .map(count -> Map.of("partialSuccess", Map.of(), "ingestedMetrics", count));
    }

    @PostMapping("/otlp/v1/traces")
    @ResponseStatus(HttpStatus.OK)
    public Mono<Map<String, Object>> ingestOtlpTraces(
            @RequestBody JsonNode payload,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId
    ) {
        String cid = correlationId != null ? correlationId : UUID.randomUUID().toString();
        return normalizationService.ingestOtlpTracesJson(payload, cid)
                .map(count -> Map.of("partialSuccess", Map.of(), "ingestedSpans", count));
    }
}
