# GhostMesh

**Explainable, Dependency-Aware Predictive Observability for Distributed Systems**

GhostMesh is a reactive, event-driven observability and failure-analysis platform for distributed microservices. Rather than waiting for static metric thresholds to be breached, GhostMesh continuously ingests OpenTelemetry signals, computes statistical baselines over streaming windows, infers dynamic service dependency graphs from distributed traces, correlates multi-signal anomalies, and generates explainable early-warning risk assessments and root-cause rankings.

> **Note on Predictive Claims:** GhostMesh distinguishes between **observed anomalies** (statistical deviations in telemetry), **estimated risk** (correlated multi-signal risk scores), and **confirmed incidents** (active alerts or service failures). It provides explainable early warnings—not guaranteed failure predictions.

---

## Why GhostMesh vs. Traditional Monitoring?

| Capability | Traditional Threshold Monitoring | GhostMesh |
|---|---|---|
| Detection | Static thresholds (`latency > 2000ms`) | Statistical baselines (Z-Score, EWMA, Rolling Window, StdDev) |
| Context | Isolated per-service alerts | Dependency-aware correlation across upstream/downstream services |
| Explainability | "Alert: CPU high" | Ranked root-cause hypotheses with supporting evidence & next-step hints |
| Signal Correlation | Separate dashboards for metrics/traces | Unified pipeline correlating latency, error rate, JVM memory, DB pool, & Kafka lag |

---

## Architecture Overview

```mermaid
flowchart LR
    subgraph Sim["Monitored Services / Simulator"]
        ORD[order-service] -->|HTTP/OTel| PAY[payment-service]
        PAY -->|HTTP/OTel| ACC[account-service]
        ORD -->|HTTP/OTel| ACC
    end

    ORD & PAY & ACC -->|OTLP gRPC/HTTP| OTEL[OTel Collector]
    OTEL -->|Traces| JAEGER[Jaeger]
    OTEL -->|Metrics| PROM[Prometheus]
    OTEL -->|OTLP HTTP| ING[telemetry-ingestion]

    ING -->|telemetry.normalized| KAFKA[(Apache Kafka)]
    KAFKA --> SP[stream-processor]
    SP -->|telemetry.features| KAFKA
    KAFKA --> AE[anomaly-engine]
    KAFKA --> TE[topology-engine]
    AE -->|anomaly.detected| KAFKA
    TE -->|service.topology.updated| KAFKA
    KAFKA --> RCE[root-cause-engine]
    RCE -->|incident.created| KAFKA
    KAFKA --> ALE[alert-engine]
    ALE -->|alert.generated / alert.resolved| KAFKA

    AE & TE & RCE & ALE <--> PG[(PostgreSQL + R2DBC)]
    SP & AE & ALE <--> REDIS[(Redis)]

    API[ghostmesh-api<br/>WebFlux + R2DBC + JWT + WS] <--> PG
    API <--> REDIS
    API <--> KAFKA
    UI[React + TypeScript<br/>Dashboard] <-->|REST + WebSocket| API
```

---

## Technology Stack

- **Backend:** Java 21, Spring Boot 3.4, Spring WebFlux, Project Reactor, Spring Data R2DBC, Flyway, Spring Security (JWT + RBAC), Bean Validation, Maven
- **Messaging:** Apache Kafka (KRaft mode), Reactor Kafka / Spring Kafka, explicit retries, Dead Letter Topics (DLTs), idempotent consumers, versioned event schemas
- **Storage:** PostgreSQL 16, Redis 7, Prometheus
- **Observability:** OpenTelemetry Collector, Micrometer, Jaeger, Grafana
- **Frontend:** React, TypeScript, Vite, Tailwind CSS, Recharts, React Flow
- **Testing & Infra:** JUnit 5, Mockito, Reactor Test, Testcontainers, Docker, Docker Compose

---

## Repository Structure

```text
ghostmesh/
├── backend/
│   ├── ghostmesh-common/      # Shared versioned Kafka event contracts & domain VOs
│   ├── ghostmesh-api/         # Core management API, JWT auth, Flyway, WebSockets
│   ├── telemetry-ingestion/   # OTLP/REST ingestion, validation, normalization
│   ├── stream-processor/      # Windowed aggregations (avg, stddev, trends, lag)
│   ├── anomaly-engine/        # Pluggable AnomalyDetectionStrategy implementations
│   ├── topology-engine/       # Trace-inferred service dependency graph
│   ├── root-cause-engine/     # Deterministic graph-based RCA & evidence ranking
│   └── alert-engine/          # Alert rules, Redis deduplication, lifecycle
├── frontend/
│   └── dashboard/             # React + TypeScript + Tailwind + React Flow UI
├── simulator/
│   ├── account-service/       # Demo microservice (port 8091)
│   ├── payment-service/       # Demo microservice (port 8092)
│   ├── order-service/         # Demo microservice (port 8093)
│   └── failure-scenarios/     # Controlled local failure scenario scripts
├── infrastructure/            # Dockerfiles, OTel, Prometheus, Grafana, Postgres init
├── docs/                      # Architecture, API, ERD, Deployment, ADRs
├── docker-compose.yml
├── .env.example
└── Makefile
```

---

## Prerequisites

- Java 21+
- Maven 3.9+
- Node.js 20+ (for local frontend development)
- Docker & Docker Compose v2+

---

## Quick Start (Docker Compose)

1. Copy the environment template:
   ```bash
   cp .env.example .env
   ```
2. Build and start the entire stack:
   ```bash
   docker compose up --build
   ```
3. Access the services:
   - **GhostMesh Dashboard:** http://localhost:3000
   - **GhostMesh API:** http://localhost:8080
   - **Jaeger UI:** http://localhost:16686
   - **Prometheus:** http://localhost:9090
   - **Grafana:** http://localhost:3001 (`admin` / `admin`)

---

## Building & Testing Locally

```bash
# Build all backend modules
cd backend && mvn clean package -DskipTests

# Run backend unit & integration tests
cd backend && mvn test

# Build simulator services
cd simulator && mvn clean package -DskipTests

# Run frontend dev server
cd frontend/dashboard && npm install && npm run dev
```

---

## Example Failure Scenario

1. Start the stack and open the **GhostMesh Dashboard** (`http://localhost:3000`).
2. Trigger gradual latency + DB pool exhaustion on `payment-service` (local dev only):
   ```bash
   curl -X POST http://localhost:8092/internal/simulator/failures/latency \
     -H "Content-Type: application/json" \
     -d '{"enabled": true, "delayMs": 450, "jitterMs": 150}'
   ```
3. `order-service` calls `payment-service` and experiences cascading latency.
4. `telemetry-ingestion` -> `stream-processor` -> `anomaly-engine` detect Z-Score & EWMA deviations on both `payment-service` and `order-service`.
5. `root-cause-engine` inspects the `topology-engine` graph (`order-service -> payment-service`) and ranks `payment-service` as the primary probable root cause with supporting metric evidence.
6. `alert-engine` emits a deduplicated `WARNING`/`CRITICAL` alert pushed to the dashboard via WebSocket.

---

## Documentation

- [System Overview](docs/architecture/SYSTEM_OVERVIEW.md)
- [Components](docs/architecture/COMPONENTS.md)
- [Data Flow](docs/architecture/DATA_FLOW.md)
- [Kafka Architecture](docs/architecture/KAFKA_ARCHITECTURE.md)
- [Failure Analysis](docs/architecture/FAILURE_ANALYSIS.md)
- [Database ERD](docs/database/ERD.md)
- [API Reference](docs/api/API_REFERENCE.md)
- [Docker Setup](docs/deployment/DOCKER_SETUP.md)
- [Local Development](docs/development/LOCAL_DEVELOPMENT.md)
- [Testing Guide](docs/development/TESTING.md)
- [ADR-001: Hybrid Architecture](docs/decisions/ADR-001-ARCHITECTURE.md)

---

## Roadmap

- [x] Phase 1: Monorepo, Maven multi-module setup, Docker Compose, core documentation
- [ ] Phase 2: `ghostmesh-api` (WebFlux, R2DBC, Flyway, JWT/RBAC, WebSocket) & `telemetry-ingestion`
- [ ] Phase 3: Kafka contracts, `stream-processor`, `anomaly-engine` (5 strategies)
- [ ] Phase 4: `topology-engine`, `root-cause-engine`, `alert-engine`
- [ ] Phase 5: Failure simulator & React observability dashboard
- [ ] Phase 6: Testcontainers integration suite & end-to-end validation
