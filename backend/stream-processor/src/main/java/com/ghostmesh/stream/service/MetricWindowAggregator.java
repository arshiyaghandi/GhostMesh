package com.ghostmesh.stream.service;

import com.ghostmesh.common.event.TelemetryFeatureEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MetricWindowAggregator {

    private record Sample(Instant timestamp, double value) {}

    private static final class WindowState {
        final List<Sample> samples = new ArrayList<>();
        Double ewma = null;
    }

    private final ConcurrentHashMap<String, WindowState> windows = new ConcurrentHashMap<>();
    private final long windowSeconds;
    private final double ewmaAlpha;
    private final int maxSamples;

    public MetricWindowAggregator(
            @Value("${ghostmesh.stream.window-seconds:30}") long windowSeconds,
            @Value("${ghostmesh.stream.ewma-alpha:0.3}") double ewmaAlpha,
            @Value("${ghostmesh.stream.max-samples-per-window:200}") int maxSamples
    ) {
        this.windowSeconds = windowSeconds;
        this.ewmaAlpha = ewmaAlpha;
        this.maxSamples = maxSamples;
    }

    public TelemetryFeatureEvent recordAndCompute(
            String tenantKey,
            String serviceName,
            String metricName,
            Instant occurredAt,
            double value
    ) {
        String key = tenantKey + ":" + serviceName + ":" + metricName;
        WindowState state = windows.computeIfAbsent(key, k -> new WindowState());

        synchronized (state) {
            Instant cutoff = occurredAt.minusSeconds(windowSeconds);
            state.samples.removeIf(s -> s.timestamp().isBefore(cutoff));
            state.samples.add(new Sample(occurredAt, value));
            state.samples.sort(Comparator.comparing(Sample::timestamp));
            while (state.samples.size() > maxSamples) {
                state.samples.remove(0);
            }

            if (state.ewma == null) {
                state.ewma = value;
            } else {
                state.ewma = ewmaAlpha * value + (1.0 - ewmaAlpha) * state.ewma;
            }

            int n = state.samples.size();
            double sum = 0.0;
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (Sample s : state.samples) {
                sum += s.value();
                if (s.value() < min) min = s.value();
                if (s.value() > max) max = s.value();
            }
            double mean = sum / n;

            double varianceSum = 0.0;
            for (Sample s : state.samples) {
                double diff = s.value() - mean;
                varianceSum += diff * diff;
            }
            double stdDev = n > 1 ? Math.sqrt(varianceSum / (n - 1)) : 0.0;
            double slope = computeTrendSlope(state.samples);

            return new TelemetryFeatureEvent(
                    serviceName,
                    metricName,
                    windowSeconds,
                    n,
                    value,
                    mean,
                    stdDev,
                    state.ewma,
                    min,
                    max,
                    slope
            );
        }
    }

    private double computeTrendSlope(List<Sample> samples) {
        int n = samples.size();
        if (n < 2) {
            return 0.0;
        }
        double sumX = 0.0, sumY = 0.0, sumXY = 0.0, sumX2 = 0.0;
        for (int i = 0; i < n; i++) {
            double x = i;
            double y = samples.get(i).value();
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumX2 += x * x;
        }
        double denom = n * sumX2 - sumX * sumX;
        return denom == 0.0 ? 0.0 : (n * sumXY - sumX * sumY) / denom;
    }
}
