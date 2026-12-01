package com.ghostmesh.simulator.account;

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
            return new Config(18, 5, 0.005, 0.42, 0.25, 2.0, false);
        }
    }

    private final AtomicReference<Config> current = new AtomicReference<>(Config.normal());

    public Config get() {
        return current.get();
    }

    public Config update(Config next) {
        current.set(next);
        return next;
    }

    public Config reset() {
        Config normal = Config.normal();
        current.set(normal);
        return normal;
    }
}
