package com.ghostmesh.ingestion.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.common.event.EventEnvelope;
import com.ghostmesh.common.event.KafkaTopics;
import com.ghostmesh.common.event.NormalizedTelemetryEvent;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderRecord;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.*;

@Service
public class TelemetryNormalizationService {

    private static final Logger log = LoggerFactory.getLogger(TelemetryNormalizationService.class);

    private final KafkaSender<String, String> kafkaSender;
    private final ObjectMapper objectMapper;
    private final UUID defaultOrgId;
    private final UUID defaultEnvId;

    public TelemetryNormalizationService(
            KafkaSender<String, String> kafkaSender,
            ObjectMapper objectMapper,
            @Value("${ghostmesh.default-organization-id:00000000-0000-0000-0000-000000000001}") UUID defaultOrgId,
            @Value("${ghostmesh.default-environment-id:00000000-0000-0000-0000-000000000002}") UUID defaultEnvId
    ) {
        this.kafkaSender = kafkaSender;
        this.objectMapper = objectMapper;
        this.defaultOrgId = defaultOrgId;
        this.defaultEnvId = defaultEnvId;
    }

    public Mono<Void> ingestNormalizedEvent(
            UUID orgId, UUID envId, String correlationId, NormalizedTelemetryEvent event
    ) {
        if (event.serviceName() == null || event.serviceName().isBlank()
                || Double.isNaN(event.value()) || Double.isInfinite(event.value())) {
            return sendToDlq(KafkaTopics.TELEMETRY_RAW, event.toString(), "Invalid telemetry value or missing serviceName");
        }

        String normalizedService = normalizeServiceName(event.serviceName());
        NormalizedTelemetryEvent normalized = new NormalizedTelemetryEvent(
                normalizedService,
                event.metricName().trim(),
                event.value(),
                event.unit(),
                event.attributes(),
                event.traceId(),
                event.spanId(),
                event.parentSpanId(),
                event.callerService() != null ? normalizeServiceName(event.callerService()) : null
        );

        UUID effectiveOrg = orgId != null ? orgId : defaultOrgId;
        UUID effectiveEnv = envId != null ? envId : defaultEnvId;
        EventEnvelope<NormalizedTelemetryEvent> envelope = EventEnvelope.of(
                correlationId, effectiveOrg, effectiveEnv, normalized);

        String key = effectiveOrg + ":" + effectiveEnv + ":" + normalizedService;
        return publishEnvelope(KafkaTopics.TELEMETRY_NORMALIZED, key, envelope);
    }

    public Mono<Integer> ingestOtlpMetricsJson(JsonNode root, String correlationId) {
        List<NormalizedTelemetryEvent> extracted = new ArrayList<>();
        JsonNode resourceMetrics = root.path("resourceMetrics");
        if (resourceMetrics.isArray()) {
            for (JsonNode rm : resourceMetrics) {
                String serviceName = extractResourceAttribute(rm.path("resource"), "service.name");
                if (serviceName == null || serviceName.isBlank()) {
                    continue;
                }
                for (JsonNode sm : rm.path("scopeMetrics")) {
                    for (JsonNode metric : sm.path("metrics")) {
                        String metricName = metric.path("name").asText();
                        String unit = metric.path("unit").asText("1");
                        extractDataPoints(metric.path("gauge").path("dataPoints"), serviceName, metricName, unit, extracted);
                        extractDataPoints(metric.path("sum").path("dataPoints"), serviceName, metricName, unit, extracted);
                        extractHistogramDataPoints(metric.path("histogram").path("dataPoints"), serviceName, metricName, unit, extracted);
                    }
                }
            }
        }
        return Flux.fromIterable(extracted)
                .flatMap(ev -> ingestNormalizedEvent(defaultOrgId, defaultEnvId, correlationId, ev))
                .then(Mono.just(extracted.size()));
    }

    public Mono<Integer> ingestOtlpTracesJson(JsonNode root, String correlationId) {
        List<NormalizedTelemetryEvent> extracted = new ArrayList<>();
        JsonNode resourceSpans = root.path("resourceSpans");
        if (resourceSpans.isArray()) {
            for (JsonNode rs : resourceSpans) {
                String serviceName = extractResourceAttribute(rs.path("resource"), "service.name");
                if (serviceName == null || serviceName.isBlank()) {
                    continue;
                }
                for (JsonNode ss : rs.path("scopeSpans")) {
                    for (JsonNode span : ss.path("spans")) {
                        String traceId = span.path("traceId").asText("");
                        String spanId = span.path("spanId").asText("");
                        String parentSpanId = span.path("parentSpanId").asText("");
                        long startNano = span.path("startTimeUnixNano").asLong(0L);
                        long endNano = span.path("endTimeUnixNano").asLong(0L);
                        double durationMs = endNano > startNano ? (endNano - startNano) / 1_000_000.0 : 0.0;
                        String caller = extractSpanAttribute(span, "peer.service");
                        if (caller == null) {
                            caller = extractSpanAttribute(span, "ghostmesh.caller");
                        }
                        int statusCode = span.path("status").path("code").asInt(0);
                        Map<String, String> attrs = Map.of(
                                "spanName", span.path("name").asText(""),
                                "statusCode", String.valueOf(statusCode)
                        );
                        extracted.add(new NormalizedTelemetryEvent(
                                serviceName,
                                "http_server_latency_ms",
                                durationMs,
                                "ms",
                                attrs,
                                traceId,
                                spanId,
                                parentSpanId,
                                caller
                        ));
                    }
                }
            }
        }
        return Flux.fromIterable(extracted)
                .flatMap(ev -> ingestNormalizedEvent(defaultOrgId, defaultEnvId, correlationId, ev))
                .then(Mono.just(extracted.size()));
    }

    private void extractDataPoints(
            JsonNode dataPoints, String serviceName, String metricName, String unit, List<NormalizedTelemetryEvent> out
    ) {
        if (!dataPoints.isArray()) return;
        for (JsonNode dp : dataPoints) {
            double val = dp.has("asDouble") ? dp.path("asDouble").asDouble() : dp.path("asInt").asDouble();
            out.add(new NormalizedTelemetryEvent(serviceName, metricName, val, unit, Map.of(), null, null, null, null));
        }
    }

    private void extractHistogramDataPoints(
            JsonNode dataPoints, String serviceName, String metricName, String unit, List<NormalizedTelemetryEvent> out
    ) {
        if (!dataPoints.isArray()) return;
        for (JsonNode dp : dataPoints) {
            long count = dp.path("count").asLong(0L);
            double sum = dp.path("sum").asDouble(0.0);
            double avg = count > 0 ? sum / count : 0.0;
            out.add(new NormalizedTelemetryEvent(serviceName, metricName, avg, unit, Map.of(), null, null, null, null));
        }
    }

    private String extractResourceAttribute(JsonNode resource, String key) {
        for (JsonNode attr : resource.path("attributes")) {
            if (key.equals(attr.path("key").asText())) {
                return attr.path("value").path("stringValue").asText(null);
            }
        }
        return null;
    }

    private String extractSpanAttribute(JsonNode span, String key) {
        for (JsonNode attr : span.path("attributes")) {
            if (key.equals(attr.path("key").asText())) {
                return attr.path("value").path("stringValue").asText(null);
            }
        }
        return null;
    }

    public String normalizeServiceName(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "-");
    }

    private Mono<Void> publishEnvelope(String topic, String key, EventEnvelope<?> envelope) {
        try {
            String json = objectMapper.writeValueAsString(envelope);
            SenderRecord<String, String, String> record = SenderRecord.create(
                    new ProducerRecord<>(topic, key, json), envelope.eventId().toString());
            return kafkaSender.send(Mono.just(record))
                    .retryWhen(Retry.backoff(3, Duration.ofMillis(100)))
                    .then()
                    .onErrorResume(err -> {
                        log.error("Failed publishing to {} after retries: {}", topic, err.getMessage());
                        return sendToDlq(topic, json, err.getMessage());
                    });
        } catch (JsonProcessingException e) {
            return sendToDlq(topic, envelope.toString(), e.getMessage());
        }
    }

    private Mono<Void> sendToDlq(String originTopic, String payload, String reason) {
        String dlqTopic = KafkaTopics.dlq(originTopic);
        String body = "{\"reason\":\"" + reason.replace("\"", "'") + "\",\"payload\":" +
                (payload.startsWith("{") ? payload : "\"" + payload.replace("\"", "'") + "\"") + "}";
        SenderRecord<String, String, String> dlqRecord = SenderRecord.create(
                new ProducerRecord<>(dlqTopic, UUID.randomUUID().toString(), body), "dlq");
        return kafkaSender.send(Mono.just(dlqRecord)).then().onErrorResume(e -> Mono.empty());
    }
}
