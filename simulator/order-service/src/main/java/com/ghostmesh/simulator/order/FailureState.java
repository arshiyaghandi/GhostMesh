package com.ghostmesh.simulator.order;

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
            boolean unavailable
    ) {
        public static Config normal() {
            return new Config(25, 8, 0.005, 0.45, 0.28, false);
        }
    }

    private final AtomicReference<Config> current = new AtomicReference<>(Config.normal());

    public Config get() { return current.get(); }
    public Config update(Config next) { current.set(next); return next; }
    public Config reset() { Config n = Config.normal(); current.set(n); return n; }
}
