# Failure Analysis & Root-Cause Reasoning

GhostMesh separates telemetry analysis into three distinct concepts:

1. **Observed Anomaly:** A statistically significant deviation of a metric (e.g., `http_server_latency_ms`, `error_rate`, `jvm_memory_used_ratio`, `db_pool_utilization`, `kafka_consumer_lag`) detected by `anomaly-engine` using Z-Score, Moving Average, EWMA, Rolling Window, or Standard Deviation.
2. **Estimated Risk:** A normalized `0.0 - 100.0` risk score combining anomaly severity, number of concurrent anomalous signals on a service, and upstream/downstream blast radius.
3. **Confirmed Incident:** A correlated incident created by `root-cause-engine` when anomalies propagate or multiple signals cross risk thresholds.

## Deterministic Root-Cause Ranking

`root-cause-engine` builds a directed subgraph of currently anomalous services from `topology-engine` and scores each candidate root cause using:
- **Topological Origin Score:** Leaf/downstream services with no anomalous dependencies rank higher than upstream callers experiencing secondary latency.
- **Temporal Precedence Score:** Services whose first anomaly timestamp precedes correlated downstream/upstream anomalies rank higher.
- **Multi-Signal Convergence Score:** Services exhibiting simultaneous resource saturation (e.g., JVM memory + DB pool + latency) rank higher than services with only latency elevation.

Every hypothesis includes human-readable `evidence` items and `recommendedNextSteps`.
