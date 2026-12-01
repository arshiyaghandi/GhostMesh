# GhostMesh API Reference

Base URL: `http://localhost:8080` (`ghostmesh-api`)

## Authentication
- `POST /api/v1/auth/login` — Authenticate with `{ "email": "...", "password": "..." }` and receive a JWT `accessToken`.
- `POST /api/v1/auth/register` — Register a new engineer user.

Default demo admin (seeded on startup): `admin@ghostmesh.io` / `ghostmesh-admin`.

All endpoints below require `Authorization: Bearer <token>`.

## Organizations & Environments
- `GET /api/v1/organizations/current`
- `GET /api/v1/environments`
- `POST /api/v1/environments` (ADMIN role)

## Services & Topology
- `GET /api/v1/services?environmentId=...`
- `POST /api/v1/services` — Register or update a monitored service.
- `GET /api/v1/topology?environmentId=...` — Returns `{ nodes, edges }` for React Flow.

## Observability, Anomalies, Incidents & Alerts
- `GET /api/v1/dashboard/summary`
- `GET /api/v1/anomalies?serviceName=...`
- `GET /api/v1/risk-assessments`
- `GET /api/v1/incidents`
- `POST /api/v1/incidents/{id}/resolve`
- `GET /api/v1/alerts`
- `POST /api/v1/alerts/{id}/acknowledge`
- `POST /api/v1/alerts/{id}/resolve`
- `GET /api/v1/alert-rules`
- `POST /api/v1/alert-rules`

## WebSocket
- `ws://localhost:8080/ws/events?token=<jwt>` — Real-time tenant-scoped stream of `anomaly.detected`, `service.topology.updated`, `incident.created`, `alert.generated`, and `alert.resolved`.

## Telemetry Ingestion (`telemetry-ingestion`, port `8081`)
- `POST /api/v1/telemetry/events` — Batch ingest normalized telemetry events.
- `POST /api/v1/otlp/v1/metrics` — OTLP/HTTP JSON metrics receiver.
- `POST /api/v1/otlp/v1/traces` — OTLP/HTTP JSON traces receiver.
