package com.ghostmesh.simulator.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    private final FailureState failureState;
    private final WebClient accountClient;
    private final WebClient paymentClient;
    private final WebClient ingestionClient;
    private final boolean trafficGeneratorEnabled;

    public OrderController(
            FailureState failureState,
            WebClient.Builder webClientBuilder,
            @Value("${ghostmesh.simulator.account-service-url:http://localhost:8091}") String accountUrl,
            @Value("${ghostmesh.simulator.payment-service-url:http://localhost:8092}") String paymentUrl,
            @Value("${ghostmesh.simulator.ingestion-url:http://localhost:8081}") String ingestionUrl,
            @Value("${ghostmesh.simulator.traffic-generator-enabled:true}") boolean trafficGeneratorEnabled
    ) {
        this.failureState = failureState;
        this.accountClient = webClientBuilder.baseUrl(accountUrl).build();
        this.paymentClient = webClientBuilder.baseUrl(paymentUrl).build();
        this.ingestionClient = webClientBuilder.baseUrl(ingestionUrl).build();
        this.trafficGeneratorEnabled = trafficGeneratorEnabled;
    }

    @PostMapping
    public Mono<Map<String, Object>> placeOrder(@RequestBody(required = false) Map<String, Object> body) {
        FailureState.Config cfg = failureState.get();
        if (cfg.unavailable()) {
            return emitTelemetry(cfg, 503, cfg.latencyMs())
                    .then(Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Order service unavailable")));
        }

        long start = System.nanoTime();
        String accountId = body != null ? String.valueOf(body.getOrDefault("accountId", "acc-1001")) : "acc-1001";
        long delay = cfg.latencyMs() + (cfg.jitterMs() > 0 ? ThreadLocalRandom.current().nextLong(cfg.jitterMs() + 1) : 0);

        Mono<Map> accountCall = accountClient.get()
                .uri("/api/accounts/{id}", accountId)
                .header("X-Caller-Service", "order-service")
                .retrieve()
                .bodyToMono(Map.class);

        Mono<Map> paymentCall = paymentClient.post()
                .uri("/api/payments/charge")
                .header("X-Caller-Service", "order-service")
                .bodyValue(Map.of("accountId", accountId, "amount", 49.99))
                .retrieve()
                .bodyToMono(Map.class);

        return Mono.zip(accountCall, paymentCall)
                .delayElement(Duration.ofMillis(Math.max(1, delay)))
                .flatMap(tuple -> {
                    double totalLatencyMs = (System.nanoTime() - start) / 1_000_000.0;
                    return emitTelemetry(cfg, 200, totalLatencyMs)
                            .thenReturn(Map.<String, Object>of(
                                    "orderStatus", "CONFIRMED",
                                    "accountId", accountId,
                                    "totalLatencyMs", totalLatencyMs
                            ));
                })
                .onErrorResume(err -> {
                    double totalLatencyMs = (System.nanoTime() - start) / 1_000_000.0;
                    return emitTelemetry(cfg, 502, totalLatencyMs)
                            .then(Mono.error(err));
                });
    }

    @Scheduled(fixedDelayString = "${ghostmesh.simulator.traffic-interval-ms:3000}")
    public void generateBackgroundTraffic() {
        if (!trafficGeneratorEnabled) {
            return;
        }
        placeOrder(Map.of("accountId", "acc-" + ThreadLocalRandom.current().nextInt(1000, 1010)))
                .subscribe(
                        ok -> {},
                        err -> log.debug("Simulated order call failed (expected during failure scenarios): {}", err.getMessage())
                );
    }

    private Mono<Void> emitTelemetry(FailureState.Config cfg, int status, double latencyMs) {
        List<Map<String, Object>> events = List.of(
                Map.of("serviceName", "order-service", "metricName", "http_server_latency_ms", "value", latencyMs,
                        "unit", "ms", "attributes", Map.of("status", String.valueOf(status)),
                        "callerService", "api-gateway"),
                Map.of("serviceName", "order-service", "metricName", "error_rate", "value", status >= 500 ? 1.0 : cfg.errorRate(),
                        "unit", "ratio", "attributes", Map.of()),
                Map.of("serviceName", "order-service", "metricName", "jvm_memory_used_ratio", "value", cfg.memoryPressureRatio(),
                        "unit", "ratio", "attributes", Map.of()),
                Map.of("serviceName", "order-service", "metricName", "db_pool_utilization", "value", cfg.dbPoolUtilization(),
                        "unit", "ratio", "attributes", Map.of())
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
