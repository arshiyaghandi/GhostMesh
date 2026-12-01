# Local Development Guide

## Running Infrastructure Only
Start Postgres, Redis, Kafka, Jaeger, OTel Collector, Prometheus, and Grafana via Docker Compose:
```bash
docker compose up -d postgres redis kafka otel-collector jaeger prometheus grafana
```

## Running Backend Services Locally
```bash
cd backend
mvn clean compile
mvn -pl ghostmesh-api spring-boot:run
```
Repeat for `telemetry-ingestion`, `stream-processor`, `anomaly-engine`, `topology-engine`, `root-cause-engine`, and `alert-engine`.

## Running the Frontend Dashboard
```bash
cd frontend/dashboard
npm install
npm run dev
```
The dashboard runs at `http://localhost:3000`.
