package com.ghostmesh.api.infrastructure.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class RealtimeEventBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(RealtimeEventBroadcaster.class);

    public record TenantBroadcast(UUID organizationId, String jsonPayload) {}

    private final Sinks.Many<TenantBroadcast> sink = Sinks.many().multicast().onBackpressureBuffer(512, false);
    private final ObjectMapper objectMapper;

    public RealtimeEventBroadcaster(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void publish(UUID organizationId, String eventType, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "type", eventType,
                    "timestamp", Instant.now().toString(),
                    "payload", payload
            ));
            sink.tryEmitNext(new TenantBroadcast(organizationId, json));
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize WebSocket event {}: {}", eventType, e.getMessage());
        }
    }

    public Flux<String> streamForOrganization(UUID organizationId) {
        return sink.asFlux()
                .filter(b -> b.organizationId().equals(organizationId))
                .map(TenantBroadcast::jsonPayload);
    }
}
