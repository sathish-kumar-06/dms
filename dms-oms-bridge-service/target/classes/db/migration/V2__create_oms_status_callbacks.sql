-- ─────────────────────────────────────────────────────────
-- V2: Create oms_status_callbacks table
-- ─────────────────────────────────────────────────────────

CREATE TABLE oms_status_callbacks (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    oms_order_id        VARCHAR(100) NOT NULL,
    dms_order_id        UUID,
    status              VARCHAR(50)  NOT NULL,
    payload             JSONB        NOT NULL,
    callback_url        VARCHAR(500) NOT NULL,
    http_status_code    INT,
    response_body       TEXT,
    attempt_count       INT          NOT NULL DEFAULT 0,
    max_attempts        INT          NOT NULL DEFAULT 5,
    next_retry_at       TIMESTAMP,
    is_delivered        BOOLEAN      NOT NULL DEFAULT FALSE,
    delivered_at        TIMESTAMP,
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_callbacks_oms_order_id  ON oms_status_callbacks(oms_order_id);
CREATE INDEX idx_callbacks_dms_order_id  ON oms_status_callbacks(dms_order_id);
CREATE INDEX idx_callbacks_is_delivered  ON oms_status_callbacks(is_delivered);
CREATE INDEX idx_callbacks_next_retry    ON oms_status_callbacks(next_retry_at)
    WHERE is_delivered = FALSE AND next_retry_at IS NOT NULL;
CREATE INDEX idx_callbacks_status        ON oms_status_callbacks(status);
CREATE INDEX idx_callbacks_created_at    ON oms_status_callbacks(created_at DESC);

-- Auto-update updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER trg_callbacks_updated_at
    BEFORE UPDATE ON oms_status_callbacks
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
