package com.ghostmesh.rca.pipeline;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.common.event.*;
import com.ghostmesh.rca.service.RootCauseAnalyzer;
import com.ghostmesh.rca.service.RootCauseAnalyzer.DependencyEdge;
import com.ghostmesh.rca.service.RootCauseAnalyzer.ObservedAnomaly;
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
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOptions;
import reactor.kafka.receiver.ReceiverRecord;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderOptions;
import reactor.kafka.sender.SenderRecord;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class RootCausePipeline {

    private static final Logger log = LoggerFactory.getLogger(RootCausePipeline.class);

    private final String bootstrapServers;
    private final ObjectMapper objectMapper;
    private final RootCauseAnalyzer analyzer;
    private final DatabaseClient databaseClient;
    private final ReactiveStringRedisTemplate redisTemplate;
    private final long correlationWindowSeconds;
    private final long incidentCooldownSeconds;
    private final double minRiskForIncident;

    private final ConcurrentHashMap<String, List<ObservedAnomaly>> anomalyWindows = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Set<DependencyEdge>> topologyCache = new ConcurrentHashMap<>();

    private KafkaSender<String, String> kafkaSender;
    private Disposable subscription;

    public RootCausePipeline(
            @Value("${spring.kafka.bootstrap-servers:localhost:9094}") String bootstrapServers,
            ObjectMapper objectMapper,
            RootCauseAnalyzer analyzer,
            DatabaseClient databaseClient,
            ReactiveStringRedisTemplate redisTemplate,
            @Value("${ghostmesh.rca.correlation-window-seconds:120}") long correlationWindowSeconds,
            @Value("${ghostmesh.rca.incident-cooldown-seconds:60}") long incidentCooldownSeconds,
            @Value("${ghostmesh.rca.min-risk-for-incident:60.0}") double minRiskForIncident
    ) {
        this.bootstrapServers = bootstrapServers;
        this.objectMapper = objectMapper;
        this.analyzer = analyzer;
        this.databaseClient = databaseClient;
        this.redisTemplate = redisTemplate;
        this.correlationWindowSeconds = correlationWindowSeconds;
        this.incidentCooldownSeconds = incidentCooldownSeconds;
        this.minRiskForIncident = minRiskForIncident;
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
                ConsumerConfig.GROUP_ID_CONFIG, "ghostmesh-root-cause-engine",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"
        );
        ReceiverOptions<String, String> options = ReceiverOptions.<String, String>create(consumerProps)
                .subscription(List.of(KafkaTopics.ANOMALY_DETECTED, KafkaTopics.SERVICE_TOPOLOGY_UPDATED));

        subscription = KafkaReceiver.create(options).receive()
                .concatMap(this::processRecord)
                .doOnError(err -> log.warn("RootCausePipeline error (retrying): {}", err.getMessage()))
                .retry()
                .subscribe();
    }

    public Mono<Void> processRecord(ReceiverRecord<String, String> record) {
        return Mono.defer(() -> {
            try {
                if (KafkaTopics.SERVICE_TOPOLOGY_UPDATED.equals(record.topic())) {
                    EventEnvelope<TopologyUpdatedEvent> env = objectMapper.readValue(
                            record.value(), new TypeReference<>() {});
                    String tenantKey = env.organizationId() + ":" + env.environmentId();
                    topologyCache.computeIfAbsent(tenantKey, k -> ConcurrentHashMap.newKeySet())
                            .add(new DependencyEdge(env.payload().sourceService(), env.payload().targetService()));
                    return Mono.empty();
                }

                EventEnvelope<AnomalyDetectedEvent> env = objectMapper.readValue(
                        record.value(), new TypeReference<>() {});
                String tenantKey = env.organizationId() + ":" + env.environmentId();
                List<ObservedAnomaly> window = anomalyWindows.computeIfAbsent(tenantKey, k -> new CopyOnWriteArrayList<>());
                Instant now = Instant.now();
                Instant cutoff = now.minusSeconds(correlationWindowSeconds);
                window.removeIf(a -> a.detectedAt().isBefore(cutoff));
                AnomalyDetectedEvent p = env.payload();
                window.add(new ObservedAnomaly(
                        p.serviceName(), p.metricName(), p.riskScore(), p.severity(), p.explanation(), env.occurredAt()));

                List<DependencyEdge> edges = List.copyOf(topologyCache.getOrDefault(tenantKey, Set.of()));
                Optional<IncidentCreatedEvent> incidentOpt = analyzer.analyze(List.copyOf(window), edges, minRiskForIncident);
                if (incidentOpt.isEmpty()) {
                    return Mono.empty();
                }

                IncidentCreatedEvent incident = incidentOpt.get();
                String cooldownKey = "ghostmesh:rca:cooldown:" + tenantKey + ":" + incident.primaryRootCauseService();
                return redisTemplate.opsForValue()
                        .setIfAbsent(cooldownKey, "1", Duration.ofSeconds(incidentCooldownSeconds))
                        .onErrorReturn(true)
                        .flatMap(isNew -> {
                            if (Boolean.FALSE.equals(isNew)) {
                                return Mono.empty();
                            }
                            return persistIncident(env.organizationId(), env.environmentId(), incident, now)
                                    .then(publishIncident(env, incident));
                        });
            } catch (Exception ex) {
                log.warn("Error processing RCA record on {}: {}", record.topic(), ex.getMessage());
                return Mono.empty();
            }
        }).doFinally(sig -> record.receiverOffset().acknowledge());
    }

    private Mono<Void> persistIncident(UUID orgId, UUID envId, IncidentCreatedEvent inc, Instant now) {
        return databaseClient.sql("""
                INSERT INTO incidents (
                    id, organization_id, environment_id, title, summary, severity, status,
                    primary_root_cause_service, confidence_score, affected_services,
                    evidence, recommended_actions, created_at
                ) VALUES (
                    :id, :orgId, :envId, :title, :summary, :severity, 'OPEN',
                    :rootCause, :confidence, :affected, :evidence, :actions, :now
                ) ON CONFLICT (id) DO NOTHING
                """)
                .bind("id", inc.incidentId())
                .bind("orgId", orgId)
                .bind("envId", envId)
                .bind("title", inc.title())
                .bind("summary", inc.summary())
                .bind("severity", inc.severity().name())
                .bind("rootCause", inc.primaryRootCauseService())
                .bind("confidence", inc.confidenceScore())
                .bind("affected", String.join(",", inc.affectedServices()))
                .bind("evidence", String.join("\n", inc.evidence()))
                .bind("actions", String.join("\n", inc.recommendedActions()))
                .bind("now", now)
                .then();
    }

    private Mono<Void> publishIncident(EventEnvelope<AnomalyDetectedEvent> src, IncidentCreatedEvent inc) {
        try {
            EventEnvelope<IncidentCreatedEvent> out = EventEnvelope.of(
                    src.correlationId(), src.organizationId(), src.environmentId(), inc);
            String json = objectMapper.writeValueAsString(out);
            String key = src.organizationId() + ":" + inc.incidentId();
            SenderRecord<String, String, String> rec = SenderRecord.create(
                    new ProducerRecord<>(KafkaTopics.INCIDENT_CREATED, key, json), out.eventId().toString());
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
