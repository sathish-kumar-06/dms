-- ─────────────────────────────────────────────────────────
-- V1: dispatch_requests
-- One row per order dispatch lifecycle.
-- An order may have multiple attempts (retries), each tracked.
-- ─────────────────────────────────────────────────────────

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE dispatch_requests (
    id                      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Order context (logical refs to order-service)
    order_id                UUID        NOT NULL,
    order_tracking_code     VARCHAR(50) NOT NULL,
    store_id                UUID        NOT NULL,
    store_code              VARCHAR(50) NOT NULL,
    city                    VARCHAR(100),

    -- Order characteristics used for scoring
    order_type              VARCHAR(20) NOT NULL DEFAULT 'STANDARD',
    priority                VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    dispatch_method         VARCHAR(20) NOT NULL DEFAULT 'AUTO',
    is_fragile              BOOLEAN     NOT NULL DEFAULT FALSE,
    requires_refrigeration  BOOLEAN     NOT NULL DEFAULT FALSE,
    package_weight_kg       DECIMAL(8,3),
    delivery_latitude       DECIMAL(10,8),
    delivery_longitude      DECIMAL(11,8),

    -- Assigned driver (logical refs to driver-service)
    assigned_driver_id      UUID,
    assigned_driver_code    VARCHAR(50),
    assigned_vendor_id      UUID,
    assigned_vehicle_id     UUID,

    -- Dispatch status
    status                  VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count           INT         NOT NULL DEFAULT 0,
    max_attempts            INT         NOT NULL DEFAULT 3,
    failure_reason          VARCHAR(300),

    -- Timing
    requested_at            TIMESTAMP   NOT NULL DEFAULT NOW(),
    dispatched_at           TIMESTAMP,
    accepted_at             TIMESTAMP,
    timeout_at              TIMESTAMP,
    completed_at            TIMESTAMP,
    created_at              TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_dispatch_status CHECK (status IN (
        'PENDING','SEARCHING','OFFERED','ACCEPTED',
        'REJECTED','TIMED_OUT','FAILED','CANCELLED','COMPLETED'
    )),
    CONSTRAINT chk_dispatch_method CHECK (dispatch_method IN ('AUTO','MANUAL','BROADCAST')),
    CONSTRAINT chk_priority        CHECK (priority IN ('LOW','NORMAL','HIGH','CRITICAL')),
    CONSTRAINT chk_order_type      CHECK (order_type IN ('STANDARD','EXPRESS','SCHEDULED','SAME_DAY'))
);

CREATE INDEX idx_dispatch_order_id      ON dispatch_requests(order_id);
CREATE INDEX idx_dispatch_tracking      ON dispatch_requests(order_tracking_code);
CREATE INDEX idx_dispatch_status        ON dispatch_requests(status);
CREATE INDEX idx_dispatch_driver_id     ON dispatch_requests(assigned_driver_id) WHERE assigned_driver_id IS NOT NULL;
CREATE INDEX idx_dispatch_city          ON dispatch_requests(city);
CREATE INDEX idx_dispatch_requested_at  ON dispatch_requests(requested_at DESC);
CREATE INDEX idx_dispatch_active        ON dispatch_requests(status, timeout_at)
    WHERE status IN ('PENDING','SEARCHING','OFFERED');

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ language 'plpgsql';

CREATE TRIGGER trg_dispatch_updated_at
    BEFORE UPDATE ON dispatch_requests FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
