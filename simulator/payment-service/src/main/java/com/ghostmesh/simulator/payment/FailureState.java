package com.ghostmesh.simulator.payment;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicReference;

@Component
public class FailureState {

    public record Config(
            long latencyMs,
            long jitterMs,
            double errorRate,
            double memoryPressureRatio,
            double dbPoolUtilization,
            double kafkaConsumerLag,
            boolean unavailable
    ) {
        public static Config normal() {
            return new Config(35, 10, 0.008, 0.48, 0.30, 5.0, false);
        }
    }

    private final AtomicReference<Config> current = new AtomicReference<>(Config.normal());

    public Config get() { return current.get(); }
    public Config update(Config next) { current.set(next); return next; }
    public Config reset() { Config n = Config.normal(); current.set(n); return n; }
}
