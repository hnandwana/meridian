-- Create the usage_events table for tracking API usage and performance metrics.
CREATE TABLE usage_events (
                              id                 UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                              tenant_id          UUID         NOT NULL REFERENCES tenants(id),


                              endpoint           VARCHAR(500) NOT NULL,
                              method             VARCHAR(10)  NOT NULL,
                              response_status    INTEGER      NOT NULL,
                              response_time_ms   INTEGER      NOT NULL,
                              bytes_transferred  BIGINT       NOT NULL,


                              called_at          TIMESTAMPTZ  NOT NULL,
                              recorded_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),

                              accepted           BOOLEAN      NOT NULL
);
-- Add indexes to optimize queries on the usage_events table, especially for filtering by tenant and time.
CREATE INDEX idx_usage_events_tenant_called
    ON usage_events (tenant_id, called_at DESC);