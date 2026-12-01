#!/usr/bin/env bash
set -euo pipefail

echo "Injecting cascading payment-service degradation (latency + memory + DB pool + Kafka lag)..."
curl -sS -X POST http://localhost:8092/internal/simulator/failures \
  -H "Content-Type: application/json" \
  -d '{
    "latencyMs": 750,
    "jitterMs": 250,
    "errorRate": 0.18,
    "memoryPressureRatio": 0.89,
    "dbPoolUtilization": 0.96,
    "kafkaConsumerLag": 1450.0,
    "unavailable": false
  }'
echo ""
echo "Cascading failure active. Watch GhostMesh Dashboard (http://localhost:3000) for anomalies, RCA ranking, and alerts."
