package com.ghostmesh.common.event;

public final class KafkaTopics {

    private KafkaTopics() {
    }

    public static final String TELEMETRY_RAW = "telemetry.raw";
    public static final String TELEMETRY_NORMALIZED = "telemetry.normalized";
    public static final String TELEMETRY_FEATURES = "telemetry.features";
    public static final String ANOMALY_DETECTED = "anomaly.detected";
    public static final String SERVICE_TOPOLOGY_UPDATED = "service.topology.updated";
    public static final String INCIDENT_CREATED = "incident.created";
    public static final String ALERT_GENERATED = "alert.generated";
    public static final String ALERT_RESOLVED = "alert.resolved";

    public static String dlq(String topic) {
        return topic + ".dlq";
    }
}
