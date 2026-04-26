-- Records each execution of the billing job — for queryable audit.
CREATE TABLE billing_job_runs
(
    id                UUID PRIMARY KEY     DEFAULT gen_random_uuid(),
    month             VARCHAR(7)  NOT NULL, -- YYYY-MM, the month being billed
    started_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at       TIMESTAMPTZ,
    status            VARCHAR(20) NOT NULL, -- RUNNING / COMPLETED / FAILED
    tenants_total     INTEGER     NOT NULL DEFAULT 0,
    tenants_succeeded INTEGER     NOT NULL DEFAULT 0,
    tenants_failed    INTEGER     NOT NULL DEFAULT 0,
    error_summary     TEXT
);

-- One billing record per (tenant, month). Duplicate runs are ignored via ON CONFLICT DO NOTHING.
CREATE TABLE billing_records
(
    id                 UUID PRIMARY KEY        DEFAULT gen_random_uuid(),
    tenant_id          UUID           NOT NULL REFERENCES tenants (id),
    month              VARCHAR(7)     NOT NULL,
    plan_code          VARCHAR(32)    NOT NULL,
    accepted_requests  BIGINT         NOT NULL,
    included_requests  BIGINT         NOT NULL,
    overage_requests   BIGINT         NOT NULL,
    overage_charge_usd NUMERIC(12, 4) NOT NULL,
    job_run_id         UUID           NOT NULL REFERENCES billing_job_runs (id),
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, month)
);

-- Indexes to optimize queries by month, which is the most common filter for both billing_records and billing_job_runs.
CREATE INDEX idx_billing_records_month ON billing_records (month);
CREATE INDEX idx_billing_job_runs_month ON billing_job_runs (month);