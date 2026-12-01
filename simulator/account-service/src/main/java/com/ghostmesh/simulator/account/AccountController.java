package com.ghostmesh.simulator.account;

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
@RequestMapping("/api/accounts")
public class AccountController {

    private final FailureState failureState;
    private final WebClient ingestionClient;

    public AccountController(
            FailureState failureState,
            WebClient.Builder webClientBuilder,
            @Value("${ghostmesh.simulator.ingestion-url:http://localhost:8081}") String ingestionUrl
    ) {
        this.failureState = failureState;
        this.ingestionClient = webClientBuilder.baseUrl(ingestionUrl).build();
    }

    @GetMapping("/{accountId}")
    public Mono<Map<String, Object>> getAccount(
            @PathVariable String accountId,
            @RequestHeader(value = "X-Caller-Service", required = false) String callerService
    ) {
        FailureState.Config cfg = failureState.get();
        if (cfg.unavailable()) {
            return emitTelemetry("account-service", callerService, cfg, 503)
                    .then(Mono.error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Simulated outage")));
        }

        long delay = cfg.latencyMs() + (cfg.jitterMs() > 0 ? ThreadLocalRandom.current().nextLong(cfg.jitterMs() + 1) : 0);
        boolean fail = ThreadLocalRandom.current().nextDouble() < cfg.errorRate();

        return Mono.delay(Duration.ofMillis(Math.max(1, delay)))
                .flatMap(ignored -> {
                    int status = fail ? 500 : 200;
                    return emitTelemetry("account-service", callerService, cfg, status)
                            .then(fail
                                    ? Mono.error(new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Simulated account error"))
                                    : Mono.just(Map.of("accountId", accountId, "status", "ACTIVE", "latencyMs", delay)));
                });
    }

    private Mono<Void> emitTelemetry(String service, String caller, FailureState.Config cfg, int status) {
        long latency = cfg.latencyMs() + (cfg.jitterMs() > 0 ? ThreadLocalRandom.current().nextLong(cfg.jitterMs() + 1) : 0);
        List<Map<String, Object>> events = List.of(
                Map.of("serviceName", service, "metricName", "http_server_latency_ms", "value", (double) latency,
                        "unit", "ms", "attributes", Map.of("status", String.valueOf(status)),
                        "callerService", caller != null ? caller : ""),
                Map.of("serviceName", service, "metricName", "error_rate", "value", status >= 500 ? 1.0 : cfg.errorRate(),
                        "unit", "ratio", "attributes", Map.of()),
                Map.of("serviceName", service, "metricName", "jvm_memory_used_ratio", "value", cfg.memoryPressureRatio(),
                        "unit", "ratio", "attributes", Map.of()),
                Map.of("serviceName", service, "metricName", "db_pool_utilization", "value", cfg.dbPoolUtilization(),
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
