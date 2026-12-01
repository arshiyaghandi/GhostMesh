package com.ghostmesh.anomaly.pipeline;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.anomaly.service.AnomalyPersistenceService;
import com.ghostmesh.anomaly.service.RiskScoringService;
import com.ghostmesh.common.event.AnomalyDetectedEvent;
import com.ghostmesh.common.event.EventEnvelope;
import com.ghostmesh.common.event.KafkaTopics;
import com.ghostmesh.common.event.TelemetryFeatureEvent;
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
import java.util.UUID;

@Component
public class AnomalyDetectionPipeline {

    private static final Logger log = LoggerFactory.getLogger(AnomalyDetectionPipeline.class);

    private final String bootstrapServers;
    private final ObjectMapper objectMapper;
    private final RiskScoringService riskScoringService;
    private final AnomalyPersistenceService persistenceService;
    private final ReactiveStringRedisTemplate redisTemplate;
    private KafkaSender<String, String> kafkaSender;
    private Disposable subscription;

    public AnomalyDetectionPipeline(
            @Value("${spring.kafka.bootstrap-servers:localhost:9094}") String bootstrapServers,
            ObjectMapper objectMapper,
            RiskScoringService riskScoringService,
            AnomalyPersistenceService persistenceService,
            ReactiveStringRedisTemplate redisTemplate
    ) {
        this.bootstrapServers = bootstrapServers;
        this.objectMapper = objectMapper;
        this.riskScoringService = riskScoringService;
        this.persistenceService = persistenceService;
        this.redisTemplate = redisTemplate;
    }

    @PostConstruct
    public void start() {
        Map<String, Object> producerProps = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.ACKS_CONFIG, "all",
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true
        );
        kafkaSender = KafkaSender.create(SenderOptions.create(producerProps));

        Map<String, Object> consumerProps = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.GROUP_ID_CONFIG, "ghostmesh-anomaly-engine",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"
        );
        ReceiverOptions<String, String> options = ReceiverOptions.<String, String>create(consumerProps)
                .subscription(List.of(KafkaTopics.TELEMETRY_FEATURES));

        subscription = KafkaReceiver.create(options).receive()
                .concatMap(this::processRecord)
                .doOnError(err -> log.warn("AnomalyDetectionPipeline error (retrying): {}", err.getMessage()))
                .retry()
                .subscribe();
    }

    public Mono<Void> processRecord(ReceiverRecord<String, String> record) {
        return Mono.defer(() -> {
            try {
                EventEnvelope<TelemetryFeatureEvent> envelope = objectMapper.readValue(
                        record.value(), new TypeReference<>() {});
                String idempKey = "ghostmesh:idemp:anomaly:" + envelope.eventId();
                return redisTemplate.opsForValue()
                        .setIfAbsent(idempKey, "1", Duration.ofMinutes(5))
                        .onErrorReturn(true)
                        .flatMap(isNew -> {
                            if (Boolean.FALSE.equals(isNew)) {
                                return Mono.empty();
                            }
                            List<AnomalyDetectedEvent> detected = riskScoringService.evaluateFeature(envelope.payload());
                            return Flux.fromIterable(detected)
                                    .concatMap(anomaly -> persistenceService
                                            .persistAnomaly(envelope.organizationId(), envelope.environmentId(), anomaly, Instant.now())
                                            .then(publishAnomaly(envelope, anomaly)))
                                    .then();
                        });
            } catch (Exception ex) {
                log.warn("Routing malformed telemetry.features record to DLQ: {}", ex.getMessage());
                SenderRecord<String, String, String> dlq = SenderRecord.create(
                        new ProducerRecord<>(KafkaTopics.dlq(KafkaTopics.TELEMETRY_FEATURES),
                                UUID.randomUUID().toString(), record.value()), "dlq");
                return kafkaSender.send(Mono.just(dlq)).then().onErrorResume(e -> Mono.empty());
            }
        }).doFinally(sig -> record.receiverOffset().acknowledge());
    }

    private Mono<Void> publishAnomaly(EventEnvelope<TelemetryFeatureEvent> src, AnomalyDetectedEvent anomaly) {
        try {
            EventEnvelope<AnomalyDetectedEvent> out = EventEnvelope.of(
                    src.correlationId(), src.organizationId(), src.environmentId(), anomaly);
            String json = objectMapper.writeValueAsString(out);
            String key = src.organizationId() + ":" + anomaly.serviceName();
            SenderRecord<String, String, String> rec = SenderRecord.create(
                    new ProducerRecord<>(KafkaTopics.ANOMALY_DETECTED, key, json), out.eventId().toString());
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
