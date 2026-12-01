package com.ghostmesh.anomaly;

import com.ghostmesh.anomaly.service.RiskScoringService;
import com.ghostmesh.anomaly.strategy.*;
import com.ghostmesh.common.event.AnomalyDetectedEvent;
import com.ghostmesh.common.event.TelemetryFeatureEvent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnomalyDetectionStrategiesTest {

    @Test
    void detectsLatencySpikeAcrossMultipleStrategies() {
        AnomalyDetectionConfig config = new AnomalyDetectionConfig();
        List<AnomalyDetectionStrategy> strategies = List.of(
                new ZScoreStrategy(),
                new MovingAverageStrategy(),
                new EwmaStrategy(),
                new RollingWindowStrategy(),
                new StandardDeviationStrategy()
        );
        RiskScoringService scoringService = new RiskScoringService(strategies, config);

        TelemetryFeatureEvent spike = new TelemetryFeatureEvent(
                "payment-service",
                "http_server_latency_ms",
                30,
                10,
                950.0,
                200.0,
                100.0,
                250.0,
                120.0,
                950.0,
                45.0
        );

        List<AnomalyDetectedEvent> events = scoringService.evaluateFeature(spike);

        assertThat(events).hasSizeGreaterThanOrEqualTo(4);
        assertThat(events).allSatisfy(e -> {
            assertThat(e.serviceName()).isEqualTo("payment-service");
            assertThat(e.riskScore()).isGreaterThan(55.0);
            assertThat(e.explanation()).isNotBlank();
        });
    }

    @Test
    void ignoresNormalTelemetryBelowMinSamplesOrThresholds() {
        AnomalyDetectionConfig config = new AnomalyDetectionConfig();
        RiskScoringService scoringService = new RiskScoringService(
                List.of(new ZScoreStrategy(), new MovingAverageStrategy(), new EwmaStrategy()),
                config
        );

        TelemetryFeatureEvent normal = new TelemetryFeatureEvent(
                "account-service", "http_server_latency_ms", 30, 10,
                52.0, 50.0, 5.0, 51.0, 42.0, 58.0, 0.2
        );

        assertThat(scoringService.evaluateFeature(normal)).isEmpty();
    }
}
