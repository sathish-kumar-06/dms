-- ─────────────────────────────────────────────────────────
-- V2: Create order_status_history table
-- Full audit trail — every status change is recorded with GPS
-- ─────────────────────────────────────────────────────────

CREATE TABLE order_status_history (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id            UUID        NOT NULL REFERENCES delivery_orders(id) ON DELETE CASCADE,
    status              VARCHAR(30) NOT NULL,
    previous_status     VARCHAR(30),
    changed_by          UUID,
    changed_by_role     VARCHAR(50),
    -- GPS at the moment of status change (driver location)
    latitude            DECIMAL(10,8),
    longitude           DECIMAL(11,8),
    notes               TEXT,
    oms_notified        BOOLEAN     NOT NULL DEFAULT FALSE,
    oms_notified_at     TIMESTAMP,
    created_at          TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_status_history_order_id   ON order_status_history(order_id);
CREATE INDEX idx_status_history_status     ON order_status_history(status);
CREATE INDEX idx_status_history_created_at ON order_status_history(created_at DESC);
