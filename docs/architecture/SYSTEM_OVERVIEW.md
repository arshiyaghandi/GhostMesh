# System Overview

GhostMesh is an **explainable, dependency-aware predictive observability platform** for distributed systems.

## Design Goals

1. **Non-Blocking End-to-End:** Every backend service uses Spring WebFlux, Project Reactor, R2DBC, and reactive Redis/Kafka clients.
2. **Multi-Tenant Isolation:** Every telemetry event, service, anomaly, topology edge, incident, and alert is scoped to `(organizationId, environmentId)`.
3. **Explainability First:** Risk scores and root-cause rankings are accompanied by explicit evidence (metric name, baseline, observed value, z-score/deviation, and dependency path).
4. **Resilient Messaging:** Kafka consumers are idempotent and route malformed or repeatedly failing payloads to Dead Letter Topics (`*.dlq`).

## High-Level Architecture

```mermaid
flowchart TB
    Services[Monitored Microservices] -->|OTLP| OTel[OTel Collector]
    OTel -->|HTTP/JSON| Ingestion[telemetry-ingestion]
    Ingestion -->|telemetry.normalized| Kafka[(Kafka)]
    Kafka --> Stream[stream-processor]
    Stream -->|telemetry.features| Kafka
    Kafka --> Anomaly[anomaly-engine]
    Kafka --> Topology[topology-engine]
    Anomaly -->|anomaly.detected| Kafka
    Topology -->|service.topology.updated| Kafka
    Kafka --> RCA[root-cause-engine]
    RCA -->|incident.created| Kafka
    Kafka --> Alert[alert-engine]
    Alert -->|alert.generated / resolved| Kafka
    Kafka --> API[ghostmesh-api]
    API -->|WebSocket + REST| UI[React Dashboard]
```
