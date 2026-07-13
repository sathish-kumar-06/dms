-- ─────────────────────────────────────────────────────────────────
-- V2: notification_preferences
-- Per-recipient channel opt-in/out for each notification type
-- ─────────────────────────────────────────────────────────────────

CREATE TABLE notification_preferences (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id    UUID        NOT NULL,
    recipient_type  VARCHAR(20) NOT NULL DEFAULT 'CUSTOMER',

    -- Channel toggles
    sms_enabled     BOOLEAN     NOT NULL DEFAULT TRUE,
    email_enabled   BOOLEAN     NOT NULL DEFAULT TRUE,
    push_enabled    BOOLEAN     NOT NULL DEFAULT TRUE,

    -- Event-level opt-outs
    order_updates   BOOLEAN     NOT NULL DEFAULT TRUE,
    driver_updates  BOOLEAN     NOT NULL DEFAULT TRUE,
    eta_updates     BOOLEAN     NOT NULL DEFAULT TRUE,
    marketing       BOOLEAN     NOT NULL DEFAULT FALSE,

    -- Contact details (denormalised for speed — no JOIN needed at send time)
    phone           VARCHAR(30),
    email           VARCHAR(150),
    fcm_token       VARCHAR(500),
    language        VARCHAR(10)  NOT NULL DEFAULT 'ar',   -- ar | en

    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_pref_recipient UNIQUE (recipient_id, recipient_type)
);

CREATE INDEX idx_pref_recipient ON notification_preferences(recipient_id);

CREATE TRIGGER trg_pref_updated_at
    BEFORE UPDATE ON notification_preferences FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
