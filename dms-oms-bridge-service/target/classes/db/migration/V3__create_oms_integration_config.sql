-- ─────────────────────────────────────────────────────────
-- V3: Create oms_integration_config table + seed
-- ─────────────────────────────────────────────────────────

CREATE TABLE oms_integration_config (
    id                      UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    environment             VARCHAR(20)  NOT NULL UNIQUE,
    oms_base_url            VARCHAR(500) NOT NULL,
    callback_url            VARCHAR(500) NOT NULL,
    auth_type               VARCHAR(30)  NOT NULL DEFAULT 'API_KEY',
    api_key_encrypted       TEXT,
    timeout_seconds         INT          NOT NULL DEFAULT 30,
    retry_max_attempts      INT          NOT NULL DEFAULT 5,
    retry_backoff_seconds   INT          NOT NULL DEFAULT 10,
    whitelisted_ips         TEXT[],
    is_active               BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_auth_type CHECK (auth_type IN ('API_KEY', 'OAUTH', 'BASIC', 'HMAC'))
);

CREATE TRIGGER trg_config_updated_at
    BEFORE UPDATE ON oms_integration_config
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Seed default config
INSERT INTO oms_integration_config (
    environment, oms_base_url, callback_url, auth_type,
    timeout_seconds, retry_max_attempts, retry_backoff_seconds, is_active
) VALUES
(
    'DEV',
    'https://oms-dev.example.com',
    'https://dms-dev.example.com/api/v1/oms-bridge/inbound/order',
    'API_KEY',
    30, 5, 10, TRUE
),
(
    'PROD',
    'https://oms.example.com',
    'https://dms.example.com/api/v1/oms-bridge/inbound/order',
    'API_KEY',
    30, 5, 10, FALSE
);
