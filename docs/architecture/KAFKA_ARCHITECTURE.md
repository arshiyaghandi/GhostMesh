# Kafka Event Architecture

All Kafka events share a versioned envelope in `ghostmesh-common` (`EventEnvelope<T>`) containing `eventId` (UUID), `schemaVersion` (e.g., `"1.0"`), `correlationId`, `organizationId`, `environmentId`, `occurredAt` (UTC `Instant`), and `payload`.

## Topics

| Topic | Producer | Consumer(s) | Key Selection | Partitions | Delivery & Retry |
|---|---|---|---|---|---|
| `telemetry.raw` | `telemetry-ingestion` (audit/raw) | `telemetry-ingestion` (internal) / audit | `organizationId:serviceName` | 3 | At-least-once; 3 retries with backoff -> `telemetry.raw.dlq` |
| `telemetry.normalized` | `telemetry-ingestion` | `stream-processor`, `topology-engine` | `organizationId:environmentId:serviceName` | 3 | At-least-once; idempotent via `eventId` in Redis; DLT `telemetry.normalized.dlq` |
| `telemetry.features` | `stream-processor` | `anomaly-engine` | `organizationId:environmentId:serviceName` | 3 | At-least-once; idempotent via `eventId`; DLT `telemetry.features.dlq` |
| `anomaly.detected` | `anomaly-engine` | `root-cause-engine`, `alert-engine`, `ghostmesh-api` | `organizationId:serviceName` | 3 | At-least-once; idempotent via `anomalyId`; DLT `anomaly.detected.dlq` |
| `service.topology.updated` | `topology-engine` | `root-cause-engine`, `ghostmesh-api` | `organizationId:environmentId` | 3 | At-least-once; idempotent edge upsert |
| `incident.created` | `root-cause-engine` | `alert-engine`, `ghostmesh-api` | `organizationId:incidentId` | 3 | At-least-once; idempotent via `incidentId` |
| `alert.generated` | `alert-engine` | `ghostmesh-api` | `organizationId:alertId` | 3 | At-least-once; Redis deduplication key |
| `alert.resolved` | `alert-engine` | `ghostmesh-api` | `organizationId:alertId` | 3 | At-least-once; idempotent state transition |

## Delivery Guarantees
GhostMesh uses **at-least-once delivery** with **idempotent consumers** (deduplicating `eventId` in Redis with configurable TTL and unique constraints in PostgreSQL). We explicitly do not claim global exactly-once semantics across Kafka + Redis + PostgreSQL.
