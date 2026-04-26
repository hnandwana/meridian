-- Create the plans table to store information about each subscription plan, including limits and overage rates.
CREATE TABLE plans (
    id                          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    code                        VARCHAR(32)     NOT NULL UNIQUE,
    requests_per_minute         INTEGER         NOT NULL,
    requests_per_day            INTEGER         NOT NULL,
    included_monthly_requests   INTEGER         NOT NULL,
    overage_rate_usd            NUMERIC(10, 6)  NOT NULL
);

-- Insert initial plan data into the plans table
INSERT INTO plans (code, requests_per_minute, requests_per_day, included_monthly_requests, overage_rate_usd)
VALUES
    ('STARTER',    20,   1000,    25000,   0.002000),
    ('GROWTH',     100,  10000,   200000,  0.001000),
    ('ENTERPRISE', 500,  100000,  1000000, 0.000500);

-- Tenants table to store information about each tenant, including a reference to the plan they are subscribed to.
CREATE TABLE tenants (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(200)    NOT NULL,
    plan_id     UUID            NOT NULL REFERENCES plans (id),
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT now()
);

-- Add an index on the plan_id column in the tenants table for faster lookups
CREATE INDEX idx_tenants_plan_id ON tenants (plan_id);
