-- Seed default demo organization, environment, and baseline alert rules
INSERT INTO organizations (id, name, slug)
VALUES ('00000000-0000-0000-0000-000000000001', 'GhostMesh Demo', 'demo')
ON CONFLICT (id) DO NOTHING;

INSERT INTO environments (id, organization_id, name, slug)
VALUES ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', 'Production', 'prod')
ON CONFLICT (id) DO NOTHING;

INSERT INTO alert_rules (id, organization_id, environment_id, name, service_pattern, metric_name, min_risk_score, severity, cooldown_seconds, enabled)
VALUES
    ('00000000-0000-0000-0000-000000000101', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002',
     'High Latency Risk', '*', 'http_server_latency_ms', 65.0, 'WARNING', 60, TRUE),
    ('00000000-0000-0000-0000-000000000102', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002',
     'Critical Error Rate Spike', '*', 'error_rate', 75.0, 'CRITICAL', 60, TRUE),
    ('00000000-0000-0000-0000-000000000103', '00000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002',
     'Resource Saturation Risk', '*', 'db_pool_utilization', 70.0, 'WARNING', 90, TRUE)
ON CONFLICT (id) DO NOTHING;
