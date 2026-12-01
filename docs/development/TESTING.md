# Testing Guide

## Unit & Integration Tests
Run all backend unit tests (and Testcontainers integration tests when Docker is running):
```bash
cd backend
mvn test
```

## Test Coverage by Module
- `ghostmesh-api`: `JwtTokenServiceTest`, `PostgresFlywayIntegrationTest` (Testcontainers PostgreSQL + Flyway + R2DBC)
- `telemetry-ingestion`: `TelemetryNormalizationServiceTest` (service normalization, NaN/DLQ routing, OTLP JSON parsing)
- `stream-processor`: `MetricWindowAggregatorTest` (moving average, stddev, EWMA, trend slope, out-of-order & window eviction)
- `anomaly-engine`: `AnomalyDetectionStrategiesTest` (Z-Score, Moving Average, EWMA, Rolling Window, Standard Deviation strategies & risk scoring)
- `topology-engine`: `TopologyGraphServiceTest` (dependency edge inference)
- `root-cause-engine`: `RootCauseAnalyzerTest` (graph + temporal + multi-signal ranking)
- `alert-engine`: `AlertRuleEvaluatorTest` (rule matching & severity escalation)

## Frontend Build Verification
```bash
cd frontend/dashboard
npm run build
```
