-- ─────────────────────────────────────────────────────────────────
-- V1: order_financials
-- One financial record per order — holds COD amount, delivery fee,
-- VAT, payment status, and reconciliation state.
-- ─────────────────────────────────────────────────────────────────
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE order_financials (
    id                  UUID          PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Order context (logical ref — no FK across services)
    order_id            UUID          NOT NULL UNIQUE,
    tracking_code       VARCHAR(50)   NOT NULL,
    store_id            UUID          NOT NULL,
    store_code          VARCHAR(50),

    -- Driver/vendor context
    driver_id           UUID,
    driver_type         VARCHAR(20),   -- OWN_DRIVER | VENDOR_DRIVER
    vendor_id           UUID,

    -- Monetary amounts (SAR, 2 d.p.)
    order_value         DECIMAL(12,2) NOT NULL DEFAULT 0.00,   -- OMS order value
    delivery_fee        DECIMAL(12,2) NOT NULL DEFAULT 0.00,   -- charged to store
    delivery_fee_vat    DECIMAL(12,2) NOT NULL DEFAULT 0.00,   -- VAT on delivery fee
    cod_amount          DECIMAL(12,2) NOT NULL DEFAULT 0.00,   -- cash collected from customer
    cod_collected       DECIMAL(12,2) NOT NULL DEFAULT 0.00,   -- actual amount collected
    driver_commission   DECIMAL(12,2) NOT NULL DEFAULT 0.00,   -- owed to driver/vendor
    dms_revenue         DECIMAL(12,2) NOT NULL DEFAULT 0.00,   -- delivery_fee - driver_commission

    currency            VARCHAR(3)    NOT NULL DEFAULT 'SAR',

    -- Payment method
    payment_method      VARCHAR(30)   NOT NULL DEFAULT 'CASH',
    -- CASH | CARD | ONLINE | WALLET

    -- COD collection status
    cod_status          VARCHAR(30)   NOT NULL DEFAULT 'PENDING',
    -- PENDING | COLLECTED | PARTIALLY_COLLECTED | WAIVED | FAILED

    cod_collected_at    TIMESTAMP,

    -- Reconciliation
    reconciled          BOOLEAN       NOT NULL DEFAULT FALSE,
    reconciled_at       TIMESTAMP,
    reconciliation_batch_id UUID,

    -- Payout
    driver_paid_out     BOOLEAN       NOT NULL DEFAULT FALSE,
    driver_payout_id    UUID,

    store_invoiced      BOOLEAN       NOT NULL DEFAULT FALSE,
    store_invoice_id    UUID,

    -- Audit
    created_at          TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_cod_status CHECK (cod_status IN (
        'PENDING','COLLECTED','PARTIALLY_COLLECTED','WAIVED','FAILED'
    )),
    CONSTRAINT chk_payment_method CHECK (payment_method IN (
        'CASH','CARD','ONLINE','WALLET'
    )),
    CONSTRAINT chk_driver_type CHECK (driver_type IN ('OWN_DRIVER','VENDOR_DRIVER') OR driver_type IS NULL)
);

CREATE INDEX idx_of_order_id         ON order_financials(order_id);
CREATE INDEX idx_of_store_id         ON order_financials(store_id);
CREATE INDEX idx_of_driver_id        ON order_financials(driver_id) WHERE driver_id IS NOT NULL;
CREATE INDEX idx_of_vendor_id        ON order_financials(vendor_id) WHERE vendor_id IS NOT NULL;
CREATE INDEX idx_of_cod_status       ON order_financials(cod_status);
CREATE INDEX idx_of_reconciled       ON order_financials(reconciled, created_at) WHERE reconciled = FALSE;
CREATE INDEX idx_of_driver_payout    ON order_financials(driver_paid_out, driver_id) WHERE driver_paid_out = FALSE;

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ language 'plpgsql';

CREATE TRIGGER trg_of_updated_at
    BEFORE UPDATE ON order_financials FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
