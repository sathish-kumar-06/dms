-- ─────────────────────────────────────────────────────────────────
-- V1: notification_logs
-- Persistent record of every notification attempted / sent
-- ─────────────────────────────────────────────────────────────────
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE notification_logs (
    id                  UUID          PRIMARY KEY DEFAULT gen_random_uuid(),

    -- What triggered this
    trigger_type        VARCHAR(50)   NOT NULL,
    -- ORDER_STATUS_CHANGED | DISPATCH_OFFER | ETA_UPDATED | MANUAL | DRIVER_OFFER

    -- Who receives it
    recipient_type      VARCHAR(20)   NOT NULL,   -- CUSTOMER | DRIVER | STORE | ADMIN
    recipient_id        UUID,
    recipient_phone     VARCHAR(30),
    recipient_email     VARCHAR(150),
    recipient_fcm_token VARCHAR(500),

    -- What order / context
    order_id            UUID,
    tracking_code       VARCHAR(50),
    order_status        VARCHAR(30),

    -- Notification content
    channel             VARCHAR(20)   NOT NULL,   -- SMS | EMAIL | PUSH | IN_APP
    template_key        VARCHAR(100)  NOT NULL,
    subject             VARCHAR(300),
    body                TEXT,

    -- Delivery outcome
    status              VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    -- PENDING | SENT | DELIVERED | FAILED | SKIPPED

    provider_message_id VARCHAR(200),            -- external ID from Twilio / FCM etc.
    provider_response   TEXT,                    -- raw provider response for debugging
    failure_reason      VARCHAR(500),

    -- Retry
    attempt_count       INT           NOT NULL DEFAULT 0,
    max_attempts        INT           NOT NULL DEFAULT 3,
    next_retry_at       TIMESTAMP,

    -- De-duplication key (channel + trigger + recipient within time window)
    dedup_key           VARCHAR(300),

    sent_at             TIMESTAMP,
    created_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_channel  CHECK (channel IN ('SMS','EMAIL','PUSH','IN_APP')),
    CONSTRAINT chk_status   CHECK (status IN ('PENDING','SENT','DELIVERED','FAILED','SKIPPED')),
    CONSTRAINT chk_recipient CHECK (recipient_type IN ('CUSTOMER','DRIVER','STORE','ADMIN'))
);

CREATE INDEX idx_notif_order_id     ON notification_logs(order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_notif_recipient    ON notification_logs(recipient_id) WHERE recipient_id IS NOT NULL;
CREATE INDEX idx_notif_status       ON notification_logs(status);
CREATE INDEX idx_notif_trigger_type ON notification_logs(trigger_type);
CREATE INDEX idx_notif_dedup        ON notification_logs(dedup_key) WHERE dedup_key IS NOT NULL;
-- Retry scheduler index
CREATE INDEX idx_notif_retry        ON notification_logs(next_retry_at, status)
    WHERE status = 'FAILED' AND next_retry_at IS NOT NULL;
-- Recent history per order
CREATE INDEX idx_notif_order_time   ON notification_logs(order_id, created_at DESC);

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ language 'plpgsql';

CREATE TRIGGER trg_notif_updated_at
    BEFORE UPDATE ON notification_logs FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
