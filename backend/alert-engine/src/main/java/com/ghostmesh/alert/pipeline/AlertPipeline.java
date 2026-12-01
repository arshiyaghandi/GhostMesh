package com.ghostmesh.alert.pipeline;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.alert.service.AlertRuleEvaluator;
import com.ghostmesh.alert.service.AlertRuleEvaluator.AlertRule;
import com.ghostmesh.common.event.*;
import com.ghostmesh.common.model.Severity;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOptions;
import reactor.kafka.receiver.ReceiverRecord;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderOptions;
import reactor.kafka.sender.SenderRecord;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class AlertPipeline {

    private static final Logger log = LoggerFactory.getLogger(AlertPipeline.class);

    private final String bootstrapServers;
    private final ObjectMapper objectMapper;
    private final AlertRuleEvaluator evaluator;
    private final DatabaseClient databaseClient;
    private final ReactiveStringRedisTemplate redisTemplate;
    private KafkaSender<String, String> kafkaSender;
    private Disposable subscription;

    public AlertPipeline(
            @Value("${spring.kafka.bootstrap-servers:localhost:9094}") String bootstrapServers,
            ObjectMapper objectMapper,
            AlertRuleEvaluator evaluator,
            DatabaseClient databaseClient,
            ReactiveStringRedisTemplate redisTemplate
    ) {
        this.bootstrapServers = bootstrapServers;
        this.objectMapper = objectMapper;
        this.evaluator = evaluator;
        this.databaseClient = databaseClient;
        this.redisTemplate = redisTemplate;
    }

    @PostConstruct
    public void start() {
        Map<String, Object> producerProps = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.ACKS_CONFIG, "all"
        );
        kafkaSender = KafkaSender.create(SenderOptions.create(producerProps));

        Map<String, Object> consumerProps = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG, "ghostmesh-alert-engine",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"
        );
        ReceiverOptions<String, String> options = ReceiverOptions.<String, String>create(consumerProps)
                .subscription(List.of(KafkaTopics.ANOMALY_DETECTED, KafkaTopics.INCIDENT_CREATED));

        subscription = KafkaReceiver.create(options).receive()
                .concatMap(this::processRecord)
                .doOnError(err -> log.warn("AlertPipeline error (retrying): {}", err.getMessage()))
                .retry()
                .subscribe();
    }

    public Mono<Void> processRecord(ReceiverRecord<String, String> record) {
        return Mono.defer(() -> {
            try {
                if (KafkaTopics.INCIDENT_CREATED.equals(record.topic())) {
                    EventEnvelope<IncidentCreatedEvent> env = objectMapper.readValue(
                            record.value(), new TypeReference<>() {});
                    IncidentCreatedEvent inc = env.payload();
                    AlertEvent alert = new AlertEvent(
                            UUID.randomUUID(),
                            null,
                            inc.primaryRootCauseService(),
                            inc.severity(),
                            "OPEN",
                            inc.title(),
                            inc.summary(),
                            "incident:" + inc.primaryRootCauseService()
                    );
                    return deduplicatePersistAndPublish(env.organizationId(), env.environmentId(),
                            env.correlationId(), alert, 90);
                }

                EventEnvelope<AnomalyDetectedEvent> env = objectMapper.readValue(
                        record.value(), new TypeReference<>() {});
                return loadEnabledRules(env.organizationId(), env.environmentId())
                        .concatMap(rule -> {
                            Optional<AlertEvent> alertOpt = evaluator.evaluate(env.payload(), rule);
                            if (alertOpt.isEmpty()) {
                                return Mono.empty();
                            }
                            return deduplicatePersistAndPublish(env.organizationId(), env.environmentId(),
                                    env.correlationId(), alertOpt.get(), rule.cooldownSeconds());
                        })
                        .then();
            } catch (Exception ex) {
                log.warn("Error processing alert record on {}: {}", record.topic(), ex.getMessage());
                return Mono.empty();
            }
        }).doFinally(sig -> record.receiverOffset().acknowledge());
    }

    private Flux<AlertRule> loadEnabledRules(UUID orgId, UUID envId) {
        return databaseClient.sql("""
                SELECT id, name, service_pattern, metric_name, min_risk_score, severity, cooldown_seconds
                FROM alert_rules
                WHERE organization_id = :orgId AND environment_id = :envId AND enabled = TRUE
                """)
                .bind("orgId", orgId)
                .bind("envId", envId)
                .map((row, meta) -> new AlertRule(
                        row.get("id", UUID.class),
                        row.get("name", String.class),
                        row.get("service_pattern", String.class),
                        row.get("metric_name", String.class),
                        row.get("min_risk_score", Double.class),
                        Severity.valueOf(row.get("severity", String.class)),
                        row.get("cooldown_seconds", Integer.class)
                ))
                .all();
    }

    private Mono<Void> deduplicatePersistAndPublish(
            UUID orgId, UUID envId, String correlationId, AlertEvent alert, int cooldownSeconds
    ) {
        String dedupKey = "ghostmesh:alert:dedup:" + orgId + ":" + envId + ":" + alert.fingerprint();
        return redisTemplate.opsForValue()
                .setIfAbsent(dedupKey, "1", Duration.ofSeconds(Math.max(10, cooldownSeconds)))
                .onErrorReturn(true)
                .flatMap(isNew -> {
                    if (Boolean.FALSE.equals(isNew)) {
                        return Mono.empty();
                    }
                    return persistAlert(orgId, envId, alert, Instant.now())
                            .then(publishAlert(orgId, envId, correlationId, alert));
                });
    }

    private Mono<Void> persistAlert(UUID orgId, UUID envId, AlertEvent alert, Instant now) {
        DatabaseClient.GenericExecuteSpec spec = databaseClient.sql("""
                INSERT INTO alerts (
                    id, organization_id, environment_id, rule_id, service_name,
                    severity, status, title, message, fingerprint, created_at
                ) VALUES (
                    :id, :orgId, :envId, :ruleId, :serviceName,
                    :severity, :status, :title, :message, :fingerprint, :now
                ) ON CONFLICT (id) DO NOTHING
                """)
                .bind("id", alert.alertId())
                .bind("orgId", orgId)
                .bind("envId", envId)
                .bind("serviceName", alert.serviceName())
                .bind("severity", alert.severity().name())
                .bind("status", alert.status())
                .bind("title", alert.title())
                .bind("message", alert.message())
                .bind("fingerprint", alert.fingerprint())
                .bind("now", now);

        if (alert.ruleId() != null) {
            spec = spec.bind("ruleId", alert.ruleId());
        } else {
            spec = spec.bindNull("ruleId", UUID.class);
        }
        return spec.then();
    }

    private Mono<Void> publishAlert(UUID orgId, UUID envId, String correlationId, AlertEvent alert) {
        try {
            EventEnvelope<AlertEvent> out = EventEnvelope.of(correlationId, orgId, envId, alert);
            String json = objectMapper.writeValueAsString(out);
            String key = orgId + ":" + alert.alertId();
            SenderRecord<String, String, String> rec = SenderRecord.create(
                    new ProducerRecord<>(KafkaTopics.ALERT_GENERATED, key, json), out.eventId().toString());
            return kafkaSender.send(Mono.just(rec)).then();
        } catch (Exception e) {
            return Mono.error(e);
        }
    }

    @PreDestroy
    public void stop() {
        if (subscription != null && !subscription.isDisposed()) {
            subscription.dispose();
        }
        if (kafkaSender != null) {
            kafkaSender.close();
        }
    }
}
