-- ─────────────────────────────────────────────────────────────────
-- V2: dispatch_offers
-- Each row = one offer sent to one driver for one dispatch attempt
-- ─────────────────────────────────────────────────────────────────

CREATE TABLE dispatch_offers (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    attempt_id      UUID        NOT NULL REFERENCES dispatch_attempts(id) ON DELETE CASCADE,
    order_id        UUID        NOT NULL,
    driver_id       UUID        NOT NULL,
    driver_code     VARCHAR(50),
    vendor_id       UUID,

    -- Offer details
    offer_round     INT         NOT NULL DEFAULT 1,
    driver_score    DECIMAL(6,4),        -- ranking score at time of offer
    distance_km     DECIMAL(8,3),        -- estimated km from driver to store
    eta_minutes     INT,                 -- estimated pickup ETA

    -- Status
    status          VARCHAR(20) NOT NULL DEFAULT 'SENT',
    -- SENT | ACCEPTED | REJECTED | EXPIRED | CANCELLED

    sent_at         TIMESTAMP   NOT NULL DEFAULT NOW(),
    responded_at    TIMESTAMP,
    expires_at      TIMESTAMP   NOT NULL,
    rejection_reason VARCHAR(200),

    CONSTRAINT chk_offer_status CHECK (status IN (
        'SENT','ACCEPTED','REJECTED','EXPIRED','CANCELLED'
    ))
);

CREATE INDEX idx_offer_attempt_id  ON dispatch_offers(attempt_id);
CREATE INDEX idx_offer_driver_id   ON dispatch_offers(driver_id);
CREATE INDEX idx_offer_order_id    ON dispatch_offers(order_id);
CREATE INDEX idx_offer_status      ON dispatch_offers(status);
-- Pending offers for expiry checks
CREATE INDEX idx_offer_pending     ON dispatch_offers(expires_at, status)
    WHERE status = 'SENT';
