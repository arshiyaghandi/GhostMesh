# GhostMesh Components

| Component | Port | Responsibility | Primary Datastores / Messaging |
|---|---|---|---|
| `ghostmesh-api` | 8080 | Auth (JWT/RBAC), org/env/service management, query APIs, WebSocket push, Flyway migrations | PostgreSQL (R2DBC), Redis, Kafka |
| `telemetry-ingestion` | 8081 | OTLP HTTP & REST telemetry validation, service ID normalization, Kafka publishing | Kafka, Redis |
| `stream-processor` | 8082 | Reactive windowed aggregations (moving avg, stddev, latency trend, error rate, consumer lag) | Kafka, Redis |
| `anomaly-engine` | 8083 | Pluggable `AnomalyDetectionStrategy` execution, risk scoring, anomaly persistence | Kafka, PostgreSQL, Redis |
| `topology-engine` | 8084 | Trace-inferred service dependency graph, edge metrics, topology change events | Kafka, PostgreSQL, Redis |
| `root-cause-engine` | 8085 | Deterministic graph-based anomaly correlation, root-cause ranking, incident creation | Kafka, PostgreSQL, Redis |
| `alert-engine` | 8086 | Alert rule evaluation, severity assignment (`INFO`/`WARNING`/`CRITICAL`), Redis deduplication | Kafka, PostgreSQL, Redis |
| `account-service` (sim) | 8091 | Simulated account microservice with local-only failure injection | OTel Collector |
| `payment-service` (sim) | 8092 | Simulated payment microservice calling `account-service` | OTel Collector |
| `order-service` (sim) | 8093 | Simulated order microservice calling `payment-service` & `account-service` | OTel Collector |
