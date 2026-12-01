-- GhostMesh Initial PostgreSQL Schema (UTC timestamps, UUID primary keys, multi-tenant isolation)

CREATE TABLE organizations (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(120) NOT NULL UNIQUE,
    slug        VARCHAR(80)  NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE environments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name            VARCHAR(80)  NOT NULL,
    slug            VARCHAR(80)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (organization_id, slug)
);

CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    email           VARCHAR(180) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    full_name       VARCHAR(120) NOT NULL,
    role            VARCHAR(40)  NOT NULL DEFAULT 'ENGINEER',
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE monitored_services (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    environment_id  UUID         NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    service_name    VARCHAR(120) NOT NULL,
    display_name    VARCHAR(160) NOT NULL,
    language        VARCHAR(60)  NOT NULL DEFAULT 'java',
    owner_team      VARCHAR(120),
    health_status   VARCHAR(32)  NOT NULL DEFAULT 'HEALTHY',
    risk_score      DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    last_seen_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (organization_id, environment_id, service_name)
);

CREATE INDEX idx_monitored_services_tenant ON monitored_services (organization_id, environment_id);

CREATE TABLE service_dependencies (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    environment_id  UUID         NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    source_service  VARCHAR(120) NOT NULL,
    target_service  VARCHAR(120) NOT NULL,
    protocol        VARCHAR(32)  NOT NULL DEFAULT 'HTTP',
    call_count      BIGINT       NOT NULL DEFAULT 0,
    avg_latency_ms  DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    error_rate      DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    last_observed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (organization_id, environment_id, source_service, target_service, protocol)
);

CREATE INDEX idx_service_dependencies_tenant ON service_dependencies (organization_id, environment_id);

CREATE TABLE anomalies (
    id              UUID PRIMARY KEY,
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    environment_id  UUID         NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    service_name    VARCHAR(120) NOT NULL,
    metric_name     VARCHAR(120) NOT NULL,
    strategy_name   VARCHAR(64)  NOT NULL,
    observed_value  DOUBLE PRECISION NOT NULL,
    baseline_value  DOUBLE PRECISION NOT NULL,
    deviation_score DOUBLE PRECISION NOT NULL,
    risk_score      DOUBLE PRECISION NOT NULL,
    severity        VARCHAR(24)  NOT NULL,
    explanation     TEXT         NOT NULL,
    detected_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_anomalies_tenant_time ON anomalies (organization_id, environment_id, detected_at DESC);
CREATE INDEX idx_anomalies_service ON anomalies (organization_id, environment_id, service_name);

CREATE TABLE risk_assessments (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    environment_id  UUID         NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    service_name    VARCHAR(120) NOT NULL,
    risk_score      DOUBLE PRECISION NOT NULL,
    risk_level      VARCHAR(24)  NOT NULL,
    contributing_signals TEXT    NOT NULL,
    summary         TEXT         NOT NULL,
    assessed_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_risk_assessments_tenant ON risk_assessments (organization_id, environment_id, assessed_at DESC);

CREATE TABLE incidents (
    id                         UUID PRIMARY KEY,
    organization_id            UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    environment_id             UUID         NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    title                      VARCHAR(240) NOT NULL,
    summary                    TEXT         NOT NULL,
    severity                   VARCHAR(24)  NOT NULL,
    status                     VARCHAR(32)  NOT NULL DEFAULT 'OPEN',
    primary_root_cause_service VARCHAR(120),
    confidence_score           DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    affected_services          TEXT         NOT NULL,
    evidence                   TEXT         NOT NULL,
    recommended_actions        TEXT         NOT NULL,
    created_at                 TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    resolved_at                TIMESTAMPTZ
);

CREATE INDEX idx_incidents_tenant_status ON incidents (organization_id, environment_id, status, created_at DESC);

CREATE TABLE alert_rules (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    environment_id  UUID         NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    name            VARCHAR(140) NOT NULL,
    service_pattern VARCHAR(120) NOT NULL DEFAULT '*',
    metric_name     VARCHAR(120) NOT NULL,
    min_risk_score  DOUBLE PRECISION NOT NULL DEFAULT 60.0,
    severity        VARCHAR(24)  NOT NULL DEFAULT 'WARNING',
    cooldown_seconds INTEGER     NOT NULL DEFAULT 120,
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE alerts (
    id              UUID PRIMARY KEY,
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    environment_id  UUID         NOT NULL REFERENCES environments(id) ON DELETE CASCADE,
    rule_id         UUID         REFERENCES alert_rules(id) ON DELETE SET NULL,
    service_name    VARCHAR(120) NOT NULL,
    severity        VARCHAR(24)  NOT NULL,
    status          VARCHAR(32)  NOT NULL DEFAULT 'OPEN',
    title           VARCHAR(240) NOT NULL,
    message         TEXT         NOT NULL,
    fingerprint     VARCHAR(255) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    acknowledged_at TIMESTAMPTZ,
    resolved_at     TIMESTAMPTZ
);

CREATE INDEX idx_alerts_tenant_status ON alerts (organization_id, environment_id, status, created_at DESC);
CREATE INDEX idx_alerts_fingerprint ON alerts (fingerprint);

CREATE TABLE failure_fingerprints (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    service_name    VARCHAR(120) NOT NULL,
    fingerprint     VARCHAR(255) NOT NULL UNIQUE,
    pattern_summary TEXT         NOT NULL,
    occurrence_count INTEGER     NOT NULL DEFAULT 1,
    first_seen_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_seen_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID         NOT NULL,
    actor_email     VARCHAR(180) NOT NULL,
    action          VARCHAR(120) NOT NULL,
    resource_type   VARCHAR(80)  NOT NULL,
    resource_id     VARCHAR(120),
    correlation_id  VARCHAR(120),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
