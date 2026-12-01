package com.ghostmesh.topology.pipeline;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ghostmesh.common.event.EventEnvelope;
import com.ghostmesh.common.event.KafkaTopics;
import com.ghostmesh.common.event.NormalizedTelemetryEvent;
import com.ghostmesh.common.event.TopologyUpdatedEvent;
import com.ghostmesh.topology.service.TopologyGraphService;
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
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.kafka.receiver.KafkaReceiver;
import reactor.kafka.receiver.ReceiverOptions;
import reactor.kafka.receiver.ReceiverRecord;
import reactor.kafka.sender.KafkaSender;
import reactor.kafka.sender.SenderOptions;
import reactor.kafka.sender.SenderRecord;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class TopologyPipeline {

    private static final Logger log = LoggerFactory.getLogger(TopologyPipeline.class);

    private final String bootstrapServers;
    private final ObjectMapper objectMapper;
    private final TopologyGraphService graphService;
    private KafkaSender<String, String> kafkaSender;
    private Disposable subscription;

    public TopologyPipeline(
            @Value("${spring.kafka.bootstrap-servers:localhost:9094}") String bootstrapServers,
            ObjectMapper objectMapper,
            TopologyGraphService graphService
    ) {
        this.bootstrapServers = bootstrapServers;
        this.objectMapper = objectMapper;
        this.graphService = graphService;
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
                ConsumerConfig.GROUP_ID_CONFIG, "ghostmesh-topology-engine",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"
        );
        ReceiverOptions<String, String> options = ReceiverOptions.<String, String>create(consumerProps)
                .subscription(List.of(KafkaTopics.TELEMETRY_NORMALIZED));

        subscription = KafkaReceiver.create(options).receive()
                .concatMap(this::processRecord)
                .doOnError(err -> log.warn("TopologyPipeline error (retrying): {}", err.getMessage()))
                .retry()
                .subscribe();
    }

    public Mono<Void> processRecord(ReceiverRecord<String, String> record) {
        return Mono.defer(() -> {
            try {
                EventEnvelope<NormalizedTelemetryEvent> envelope = objectMapper.readValue(
                        record.value(), new TypeReference<>() {});
                Optional<TopologyUpdatedEvent> edgeOpt = graphService.extractEdge(envelope.payload());
                if (edgeOpt.isEmpty()) {
                    return Mono.empty();
                }
                TopologyUpdatedEvent edge = edgeOpt.get();
                return graphService.upsertEdgeAndServices(
                                envelope.organizationId(), envelope.environmentId(), edge, Instant.now())
                        .then(publishTopologyUpdate(envelope, edge));
            } catch (Exception ex) {
                log.debug("Skipping topology record: {}", ex.getMessage());
                return Mono.empty();
            }
        }).doFinally(sig -> record.receiverOffset().acknowledge());
    }

    private Mono<Void> publishTopologyUpdate(EventEnvelope<NormalizedTelemetryEvent> src, TopologyUpdatedEvent edge) {
        try {
            EventEnvelope<TopologyUpdatedEvent> out = EventEnvelope.of(
                    src.correlationId(), src.organizationId(), src.environmentId(), edge);
            String json = objectMapper.writeValueAsString(out);
            String key = src.organizationId() + ":" + src.environmentId();
            SenderRecord<String, String, String> rec = SenderRecord.create(
                    new ProducerRecord<>(KafkaTopics.SERVICE_TOPOLOGY_UPDATED, key, json), out.eventId().toString());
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
