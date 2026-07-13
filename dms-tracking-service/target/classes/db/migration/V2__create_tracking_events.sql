-- ─────────────────────────────────────────────────────────────
-- V2: tracking_events
-- Immutable append-only log — every status change and GPS ping
-- that is relevant to the customer-facing timeline.
-- ─────────────────────────────────────────────────────────────

CREATE TABLE tracking_events (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id        UUID         NOT NULL,
    tracking_code   VARCHAR(50)  NOT NULL,

    event_type      VARCHAR(50)  NOT NULL,
    -- STATUS_CHANGED | LOCATION_UPDATED | ETA_UPDATED | MILESTONE

    order_status    VARCHAR(30),
    description     TEXT,              -- customer-facing message

    -- Location at the time of this event
    latitude        DECIMAL(10,8),
    longitude       DECIMAL(11,8),

    -- ETA at time of event
    eta_minutes     INT,
    estimated_arrival TIMESTAMP,

    occurred_at     TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_event_type CHECK (event_type IN (
        'STATUS_CHANGED','LOCATION_UPDATED','ETA_UPDATED','MILESTONE'
    ))
);

CREATE INDEX idx_te_order_id       ON tracking_events(order_id);
CREATE INDEX idx_te_tracking_code  ON tracking_events(tracking_code);
CREATE INDEX idx_te_occurred_at    ON tracking_events(order_id, occurred_at DESC);
CREATE INDEX idx_te_event_type     ON tracking_events(event_type);
