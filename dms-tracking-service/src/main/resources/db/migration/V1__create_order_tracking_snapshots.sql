-- ─────────────────────────────────────────────────────────────
-- V1: order_tracking_snapshots
-- One row per order — the live tracking state (upserted on each ping)
-- Also kept in Redis for sub-second reads; DB is the persistent fallback.
-- ─────────────────────────────────────────────────────────────
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE order_tracking_snapshots (
    id                  UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id            UUID          NOT NULL UNIQUE,
    tracking_code       VARCHAR(50)   NOT NULL UNIQUE,

    -- Order context
    order_status        VARCHAR(30)   NOT NULL,
    store_id            UUID,
    store_lat           DECIMAL(10,8),
    store_lon           DECIMAL(11,8),
    dest_lat            DECIMAL(10,8),
    dest_lon            DECIMAL(11,8),
    dest_address        TEXT,

    -- Driver context
    driver_id           UUID,
    driver_name         VARCHAR(200),
    driver_phone        VARCHAR(30),
    driver_lat          DECIMAL(10,8),
    driver_lon          DECIMAL(11,8),
    driver_speed_kmh    DECIMAL(6,2),
    driver_heading      DECIMAL(5,2),
    driver_location_at  TIMESTAMP,

    -- ETA
    eta_minutes         INT,
    eta_updated_at      TIMESTAMP,
    estimated_arrival   TIMESTAMP,

    -- Milestone timestamps
    picked_up_at        TIMESTAMP,
    in_transit_at       TIMESTAMP,
    near_destination_at TIMESTAMP,
    delivered_at        TIMESTAMP,

    created_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_order_status CHECK (order_status IN (
        'OMS_RECEIVED','STORE_NOTIFIED','PACKAGE_READY','READY_TO_DISPATCH',
        'DRIVER_ASSIGNED','DRIVER_ACCEPTED','PICKUP_IN_PROGRESS','PICKED_UP',
        'IN_TRANSIT','NEAR_DESTINATION','DELIVERED','DELIVERY_FAILED',
        'RESCHEDULED','CANCELLED','RETURNED_TO_STORE'
    ))
);

CREATE INDEX idx_snapshot_order_id      ON order_tracking_snapshots(order_id);
CREATE INDEX idx_snapshot_tracking_code ON order_tracking_snapshots(tracking_code);
CREATE INDEX idx_snapshot_driver_id     ON order_tracking_snapshots(driver_id) WHERE driver_id IS NOT NULL;
CREATE INDEX idx_snapshot_status        ON order_tracking_snapshots(order_status);

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ language 'plpgsql';

CREATE TRIGGER trg_snapshot_updated_at
    BEFORE UPDATE ON order_tracking_snapshots FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
