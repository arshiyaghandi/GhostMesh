package com.ghostmesh.api.infrastructure.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.common.event.KafkaTopics;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOptions;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class KafkaRealtimeRelay {

    private static final Logger log = LoggerFactory.getLogger(KafkaRealtimeRelay.class);

    private final String bootstrapServers;
    private final ObjectMapper objectMapper;
    private final RealtimeEventBroadcaster broadcaster;
    private Disposable subscription;

    public KafkaRealtimeRelay(
            @Value("${spring.kafka.bootstrap-servers:localhost:9094}") String bootstrapServers,
            ObjectMapper objectMapper,
            RealtimeEventBroadcaster broadcaster
    ) {
        this.bootstrapServers = bootstrapServers;
        this.objectMapper = objectMapper;
        this.broadcaster = broadcaster;
    }

    @PostConstruct
    public void start() {
        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG, "ghostmesh-api-ws-relay",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest"
        );

        ReceiverOptions<String, String> options = ReceiverOptions.<String, String>create(props)
                .subscription(List.of(
                        KafkaTopics.ANOMALY_DETECTED,
                        KafkaTopics.SERVICE_TOPOLOGY_UPDATED,
                        KafkaTopics.INCIDENT_CREATED,
                        KafkaTopics.ALERT_GENERATED,
                        KafkaTopics.ALERT_RESOLVED
                ));

        subscription = KafkaReceiver.create(options).receive()
                .doOnNext(record -> {
                    try {
                        JsonNode root = objectMapper.readTree(record.value());
                        String orgIdStr = root.path("organizationId").asText(null);
                        if (orgIdStr != null) {
                            UUID orgId = UUID.fromString(orgIdStr);
                            broadcaster.publish(orgId, record.topic(), root.path("payload"));
                        }
                    } catch (Exception e) {
                        log.debug("Failed to relay Kafka record on {}: {}", record.topic(), e.getMessage());
                    } finally {
                        record.receiverOffset().acknowledge();
                    }
                })
                .doOnError(err -> log.warn("KafkaRealtimeRelay error (will retry): {}", err.getMessage()))
                .retry()
                .subscribe();
    }

    @PreDestroy
    public void stop() {
        if (subscription != null && !subscription.isDisposed()) {
            subscription.dispose();
        }
    }
}
