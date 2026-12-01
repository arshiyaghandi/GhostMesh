package com.ghostmesh.stream;

import com.ghostmesh.common.event.TelemetryFeatureEvent;
import com.ghostmesh.stream.service.MetricWindowAggregator;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MetricWindowAggregatorTest {

    @Test
    void computesMovingAverageStdDevEwmaAndTrend() {
        MetricWindowAggregator aggregator = new MetricWindowAggregator(60, 0.5, 50);
        Instant base = Instant.parse("2026-12-01T12:00:00Z");

        aggregator.recordAndCompute("org:env", "payment-service", "http_server_latency_ms", base, 100.0);
        aggregator.recordAndCompute("org:env", "payment-service", "http_server_latency_ms", base.plusSeconds(1), 120.0);
        aggregator.recordAndCompute("org:env", "payment-service", "http_server_latency_ms", base.plusSeconds(2), 140.0);
        TelemetryFeatureEvent result = aggregator.recordAndCompute(
                "org:env", "payment-service", "http_server_latency_ms", base.plusSeconds(3), 160.0);

        assertThat(result.sampleCount()).isEqualTo(4);
        assertThat(result.movingAverage()).isCloseTo(130.0, within(0.01));
        assertThat(result.min()).isCloseTo(100.0, within(0.01));
        assertThat(result.max()).isCloseTo(160.0, within(0.01));
        assertThat(result.trendSlope()).isCloseTo(20.0, within(0.01));
        assertThat(result.standardDeviation()).isGreaterThan(20.0);
    }

    @Test
    void handlesOutOfOrderSamplesAndEvictsExpired() {
        MetricWindowAggregator aggregator = new MetricWindowAggregator(10, 0.3, 50);
        Instant t0 = Instant.parse("2026-12-01T12:00:00Z");

        aggregator.recordAndCompute("org:env", "order-service", "latency", t0, 50.0);
        // Out-of-order sample 2s later than t0, then sample at t0+15s evicts t0 and t0+2s
        aggregator.recordAndCompute("org:env", "order-service", "latency", t0.plusSeconds(2), 60.0);
        TelemetryFeatureEvent afterEviction = aggregator.recordAndCompute(
                "org:env", "order-service", "latency", t0.plusSeconds(15), 80.0);

        assertThat(afterEviction.sampleCount()).isEqualTo(1);
        assertThat(afterEviction.latestValue()).isCloseTo(80.0, within(0.01));
    }
}
