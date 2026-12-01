package com.ghostmesh.stream.pipeline;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.common.event.EventEnvelope;
import com.ghostmesh.common.event.KafkaTopics;
import com.ghostmesh.common.event.NormalizedTelemetryEvent;
import com.ghostmesh.common.event.TelemetryFeatureEvent;
import com.ghostmesh.stream.service.MetricWindowAggregator;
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
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOptions;
import reactor.kafka.receiver.ReceiverRecord;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderOptions;
import reactor.kafka.sender.SenderRecord;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class StreamProcessingPipeline {

    private static final Logger log = LoggerFactory.getLogger(StreamProcessingPipeline.class);

    private final String bootstrapServers;
    private final ObjectMapper objectMapper;
    private final MetricWindowAggregator aggregator;
    private final ReactiveStringRedisTemplate redisTemplate;
    private KafkaSender<String, String> kafkaSender;
    private Disposable subscription;

    public StreamProcessingPipeline(
            @Value("${spring.kafka.bootstrap-servers:localhost:9094}") String bootstrapServers,
            ObjectMapper objectMapper,
            MetricWindowAggregator aggregator,
            ReactiveStringRedisTemplate redisTemplate
    ) {
        this.bootstrapServers = bootstrapServers;
        this.objectMapper = objectMapper;
        this.aggregator = aggregator;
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
                ConsumerConfig.GROUP_ID_CONFIG, "ghostmesh-stream-processor",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"
        );
        ReceiverOptions<String, String> receiverOptions = ReceiverOptions.<String, String>create(consumerProps)
                .subscription(List.of(KafkaTopics.TELEMETRY_NORMALIZED));

        subscription = KafkaReceiver.create(receiverOptions).receive()
                .concatMap(this::processRecord)
                .doOnError(err -> log.warn("StreamProcessingPipeline error (retrying): {}", err.getMessage()))
                .retry()
                .subscribe();
    }

    public Mono<Void> processRecord(ReceiverRecord<String, String> record) {
        return Mono.defer(() -> {
            try {
                EventEnvelope<NormalizedTelemetryEvent> envelope = objectMapper.readValue(
                        record.value(), new TypeReference<>() {});
                String idempotencyKey = "ghostmesh:idemp:stream:" + envelope.eventId();
                return redisTemplate.opsForValue()
                        .setIfAbsent(idempotencyKey, "1", Duration.ofMinutes(5))
                        .onErrorReturn(true)
                        .flatMap(isNew -> {
                            if (Boolean.FALSE.equals(isNew)) {
                                return Mono.empty();
                            }
                            NormalizedTelemetryEvent payload = envelope.payload();
                            String tenantKey = envelope.organizationId() + ":" + envelope.environmentId();
                            TelemetryFeatureEvent feature = aggregator.recordAndCompute(
                                    tenantKey, payload.serviceName(), payload.metricName(),
                                    envelope.occurredAt(), payload.value());
                            EventEnvelope<TelemetryFeatureEvent> out = EventEnvelope.of(
                                    envelope.correlationId(), envelope.organizationId(),
                                    envelope.environmentId(), feature);
                            String outJson = toJson(out);
                            String outKey = tenantKey + ":" + payload.serviceName();
                            SenderRecord<String, String, String> senderRecord = SenderRecord.create(
                                    new ProducerRecord<>(KafkaTopics.TELEMETRY_FEATURES, outKey, outJson),
                                    out.eventId().toString());
                            return kafkaSender.send(Mono.just(senderRecord)).then();
                        });
            } catch (Exception ex) {
                log.warn("Routing malformed telemetry.normalized record to DLQ: {}", ex.getMessage());
                SenderRecord<String, String, String> dlq = SenderRecord.create(
                        new ProducerRecord<>(KafkaTopics.dlq(KafkaTopics.TELEMETRY_NORMALIZED),
                                UUID.randomUUID().toString(), record.value()), "dlq");
                return kafkaSender.send(Mono.just(dlq)).then().onErrorResume(e -> Mono.empty());
            }
        }).doFinally(sig -> record.receiverOffset().acknowledge());
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Serialization failed", e);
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
