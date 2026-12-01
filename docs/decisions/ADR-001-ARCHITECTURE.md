# ADR-001: Hybrid Event-Driven Microservices Architecture

## Status
Accepted

## Context
GhostMesh must ingest high-throughput OpenTelemetry telemetry, compute real-time streaming aggregations, run pluggable statistical anomaly detection, infer dynamic service topologies, correlate anomalies for root-cause analysis, and expose a multi-tenant management API with WebSocket push updates.

We considered three architectural styles:
1. **Monolith:** Simple deployment, but telemetry ingestion spikes would contend with management API and heavy analytics workloads.
2. **Pure Microservices per Domain Entity:** High operational overhead for managing 15+ services and distributed transactions.
3. **Hybrid Architecture (Chosen):** Separate independently scalable ingestion and processing engines (`telemetry-ingestion`, `stream-processor`, `anomaly-engine`, `topology-engine`, `root-cause-engine`, `alert-engine`) communicating via versioned Kafka events, paired with a modular management API (`ghostmesh-api`) using clean/hexagonal architecture.

## Decision
- Use **Spring WebFlux + Project Reactor + R2DBC** across all backend services to avoid thread-per-request blocking on I/O.
- Use **Apache Kafka** as the asynchronous backbone with explicit retry topics / Dead Letter Topics (`*.dlq`) and Redis-backed idempotency.
- Share immutable event contracts in `ghostmesh-common` to enforce schema consistency without runtime coupling.
- Use **PostgreSQL (R2DBC)** as the system of record for multi-tenant metadata, anomalies, topology edges, incidents, and alerts, managed via **Flyway** migrations owned by `ghostmesh-api`.
- Use **deterministic, explainable graph + statistical rules** in `root-cause-engine` rather than opaque ML/AI models so every risk assessment includes human-verifiable evidence.

## Trade-offs
- **Eventual Consistency:** Topology updates and root-cause correlations lag behind raw telemetry by a few seconds (acceptable for observability; mitigated with correlation IDs and UTC timestamps).
- **Schema Governance:** Sharing `ghostmesh-common` in a monorepo simplifies contract evolution during early development; if services split into separate repos later, contracts should be published as versioned artifacts.
- **No Global Exactly-Once:** Processing is **at-least-once** with idempotent consumers (via `eventId` deduplication in Redis/Postgres) rather than distributed XA transactions.
