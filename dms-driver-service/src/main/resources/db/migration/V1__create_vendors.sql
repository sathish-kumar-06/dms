-- ─────────────────────────────────────────────────────────
-- V1: Create vendors table
-- Third-party delivery companies contracted by DMS
-- ─────────────────────────────────────────────────────────

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE vendors (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    vendor_code         VARCHAR(50)  NOT NULL UNIQUE,
    vendor_name         VARCHAR(200) NOT NULL,
    vendor_name_ar      VARCHAR(200),
    contact_name        VARCHAR(150),
    contact_phone       VARCHAR(30),
    contact_email       VARCHAR(150),
    contract_start_date DATE,
    contract_end_date   DATE,
    base_rate_per_km    DECIMAL(8,2),
    base_rate_per_order DECIMAL(8,2),
    currency            VARCHAR(5)   NOT NULL DEFAULT 'SAR',
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    is_active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_vendor_status CHECK (status IN ('ACTIVE','INACTIVE','SUSPENDED'))
);

CREATE INDEX idx_vendors_code   ON vendors(vendor_code);
CREATE INDEX idx_vendors_status ON vendors(status);

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ language 'plpgsql';

CREATE TRIGGER trg_vendors_updated_at
    BEFORE UPDATE ON vendors FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
