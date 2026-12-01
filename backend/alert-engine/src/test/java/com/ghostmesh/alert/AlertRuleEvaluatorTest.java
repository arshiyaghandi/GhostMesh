package com.ghostmesh.alert;

import com.ghostmesh.alert.service.AlertRuleEvaluator;
import com.ghostmesh.alert.service.AlertRuleEvaluator.AlertRule;
import com.ghostmesh.common.event.AlertEvent;
import com.ghostmesh.common.event.AnomalyDetectedEvent;
import com.ghostmesh.common.model.Severity;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AlertRuleEvaluatorTest {

    @Test
    void triggersAlertWhenRuleMatchesAndRiskExceedsThreshold() {
        AlertRuleEvaluator evaluator = new AlertRuleEvaluator();
        AlertRule rule = new AlertRule(
                UUID.randomUUID(), "High Latency Risk", "payment-*",
                "http_server_latency_ms", 65.0, Severity.WARNING, 60
        );
        AnomalyDetectedEvent anomaly = new AnomalyDetectedEvent(
                UUID.randomUUID(), "payment-service", "http_server_latency_ms",
                "Z_SCORE", 900.0, 150.0, 4.5, 84.0, Severity.CRITICAL, "Spike detected"
        );

        Optional<AlertEvent> alert = evaluator.evaluate(anomaly, rule);

        assertThat(alert).isPresent();
        assertThat(alert.get().severity()).isEqualTo(Severity.CRITICAL);
        assertThat(alert.get().serviceName()).isEqualTo("payment-service");
    }
}
