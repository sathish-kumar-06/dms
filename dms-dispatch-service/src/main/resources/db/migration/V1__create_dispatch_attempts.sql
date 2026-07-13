-- ─────────────────────────────────────────────────────────────────
-- V1: dispatch_attempts
-- One row per dispatch lifecycle (order → driver assignment)
-- ─────────────────────────────────────────────────────────────────
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE dispatch_attempts (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id            UUID        NOT NULL,
    tracking_code       VARCHAR(50) NOT NULL,
    store_id            UUID        NOT NULL,
    store_code          VARCHAR(50),
    city                VARCHAR(100),
    order_type          VARCHAR(20),
    priority            VARCHAR(20),
    requires_refrigeration BOOLEAN  NOT NULL DEFAULT FALSE,
    package_weight_kg   DECIMAL(8,2),

    -- Dispatch configuration
    dispatch_method     VARCHAR(20) NOT NULL DEFAULT 'AUTO',
    -- AUTO | MANUAL | BROADCAST

    -- Outcome
    status              VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    -- PENDING | IN_PROGRESS | ASSIGNED | FAILED | CANCELLED | ESCALATED

    assigned_driver_id  UUID,
    assigned_vehicle_id UUID,
    assigned_vendor_id  UUID,
    assigned_at         TIMESTAMP,

    -- Tracking
    attempt_number      INT         NOT NULL DEFAULT 1,
    total_offers_sent   INT         NOT NULL DEFAULT 0,
    rounds_completed    INT         NOT NULL DEFAULT 0,
    failure_reason      VARCHAR(300),

    -- Broadcast window (BROADCAST mode)
    broadcast_expires_at TIMESTAMP,

    -- Timing
    created_at          TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP   NOT NULL DEFAULT NOW(),
    completed_at        TIMESTAMP,

    CONSTRAINT chk_dispatch_method CHECK (dispatch_method IN ('AUTO','MANUAL','BROADCAST')),
    CONSTRAINT chk_dispatch_status CHECK (status IN (
        'PENDING','IN_PROGRESS','ASSIGNED','FAILED','CANCELLED','ESCALATED'
    ))
);

CREATE INDEX idx_dispatch_order_id    ON dispatch_attempts(order_id);
CREATE INDEX idx_dispatch_status      ON dispatch_attempts(status);
CREATE INDEX idx_dispatch_city        ON dispatch_attempts(city);
CREATE INDEX idx_dispatch_driver_id   ON dispatch_attempts(assigned_driver_id) WHERE assigned_driver_id IS NOT NULL;
CREATE INDEX idx_dispatch_created_at  ON dispatch_attempts(created_at DESC);
-- Active dispatches for scheduler polling
CREATE INDEX idx_dispatch_active      ON dispatch_attempts(status, created_at)
    WHERE status IN ('PENDING','IN_PROGRESS');

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ language 'plpgsql';

CREATE TRIGGER trg_dispatch_updated_at
    BEFORE UPDATE ON dispatch_attempts FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
