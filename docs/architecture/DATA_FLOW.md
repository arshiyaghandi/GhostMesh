# Data Flow

```mermaid
sequenceDiagram
    participant Sim as Order/Payment/Account
    participant OTel as OTel Collector
    participant Ing as telemetry-ingestion
    participant K as Kafka
    participant SP as stream-processor
    participant AE as anomaly-engine
    participant TE as topology-engine
    participant RCE as root-cause-engine
    participant ALE as alert-engine
    participant API as ghostmesh-api

    Sim->>OTel: OTLP Metrics & Traces
    OTel->>Ing: POST /api/v1/otlp/v1/metrics & /v1/traces
    Ing->>K: Publish telemetry.normalized (and raw trace edges)
    K->>SP: Consume telemetry.normalized
    SP->>K: Publish telemetry.features (windowed stats)
    K->>AE: Consume telemetry.features
    AE->>K: Publish anomaly.detected
    K->>TE: Consume telemetry.normalized (trace spans)
    TE->>K: Publish service.topology.updated
    K->>RCE: Consume anomaly.detected + topology
    RCE->>K: Publish incident.created (with ranked root causes)
    K->>ALE: Consume anomaly.detected + incident.created
    ALE->>K: Publish alert.generated / alert.resolved
    K->>API: Consume real-time events
    API-->>UI: WebSocket push (/ws/events)
```
