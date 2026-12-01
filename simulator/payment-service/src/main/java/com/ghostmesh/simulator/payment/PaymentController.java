package com.ghostmesh.simulator.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final FailureState failureState;
    private final WebClient accountClient;
    private final WebClient ingestionClient;

    public PaymentController(
            FailureState failureState,
            WebClient.Builder webClientBuilder,
            @Value("${ghostmesh.simulator.account-service-url:http://localhost:8091}") String accountUrl,
            @Value("${ghostmesh.simulator.ingestion-url:http://localhost:8081}") String ingestionUrl
    ) {
        this.failureState = failureState;
        this.accountClient = webClientBuilder.baseUrl(accountUrl).build();
        this.ingestionClient = webClientBuilder.baseUrl(ingestionUrl).build();
    }

    @PostMapping("/charge")
    public Mono<Map<String, Object>> charge(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Caller-Service", required = false) String callerService
    ) {
        FailureState.Config cfg = failureState.get();
        if (cfg.unavailable()) {
            return emitTelemetry(callerService, cfg, 503, cfg.latencyMs())
                    .then(Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Payment service unavailable")));
        }

        long start = System.nanoTime();
        String accountId = String.valueOf(body.getOrDefault("accountId", "acc-1001"));
        long delay = cfg.latencyMs() + (cfg.jitterMs() > 0 ? ThreadLocalRandom.current().nextLong(cfg.jitterMs() + 1) : 0);
        boolean fail = ThreadLocalRandom.current().nextDouble() < cfg.errorRate();

        return accountClient.get()
                .uri("/api/accounts/{id}", accountId)
                .header("X-Caller-Service", "payment-service")
                .retrieve()
                .bodyToMono(Map.class)
                .delayElement(Duration.ofMillis(Math.max(1, delay)))
                .flatMap(acc -> {
                    double totalLatencyMs = (System.nanoTime() - start) / 1_000_000.0;
                    int status = fail ? 500 : 200;
                    return emitTelemetry(callerService, cfg, status, totalLatencyMs)
                            .then(fail
                                    ? Mono.error(new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Simulated payment failure"))
                                    : Mono.just(Map.<String, Object>of("paymentStatus", "CHARGED", "accountId", accountId, "latencyMs", totalLatencyMs)));
                })
                .onErrorResume(err -> {
                    double totalLatencyMs = (System.nanoTime() - start) / 1_000_000.0;
                    return emitTelemetry(callerService, cfg, 502, totalLatencyMs)
                            .then(Mono.error(err));
                });
    }

    private Mono<Void> emitTelemetry(String caller, FailureState.Config cfg, int status, double latencyMs) {
        List<Map<String, Object>> events = List.of(
                Map.of("serviceName", "payment-service", "metricName", "http_server_latency_ms", "value", latencyMs,
                        "unit", "ms", "attributes", Map.of("status", String.valueOf(status)),
                        "callerService", caller != null ? caller : ""),
                Map.of("serviceName", "payment-service", "metricName", "error_rate", "value", status >= 500 ? 1.0 : cfg.errorRate(),
                        "unit", "ratio", "attributes", Map.of()),
                Map.of("serviceName", "payment-service", "metricName", "jvm_memory_used_ratio", "value", cfg.memoryPressureRatio(),
                        "unit", "ratio", "attributes", Map.of()),
                Map.of("serviceName", "payment-service", "metricName", "db_pool_utilization", "value", cfg.dbPoolUtilization(),
                        "unit", "ratio", "attributes", Map.of()),
                Map.of("serviceName", "payment-service", "metricName", "kafka_consumer_lag", "value", cfg.kafkaConsumerLag(),
                        "unit", "messages", "attributes", Map.of())
        );
        return ingestionClient.post()
                .uri("/api/v1/telemetry/events")
                .bodyValue(Map.of("events", events))
                .retrieve()
                .toBodilessEntity()
                .then()
                .onErrorResume(e -> Mono.empty());
    }
}
