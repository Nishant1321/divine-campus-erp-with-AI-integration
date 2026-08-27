CREATE TABLE IF NOT EXISTS audit_logs (
    id              BIGSERIAL PRIMARY KEY,
    action          VARCHAR(80)  NOT NULL,
    category        VARCHAR(40)  NOT NULL,
    tenant_id       VARCHAR(50)  NOT NULL,
    actor_username  VARCHAR(150) NOT NULL,
    actor_role      VARCHAR(30)  NOT NULL,
    summary         VARCHAR(500) NOT NULL,
    entity_id       BIGINT,
    occurred_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_tenant_occurred
    ON audit_logs (tenant_id, occurred_at DESC);

CREATE INDEX IF NOT EXISTS idx_audit_logs_occurred
    ON audit_logs (occurred_at DESC);
