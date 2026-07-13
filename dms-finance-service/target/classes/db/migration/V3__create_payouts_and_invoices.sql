-- ─────────────────────────────────────────────────────────────────
-- V3: payouts  (driver / vendor settlement batches)
--     invoices (store billing)
-- ─────────────────────────────────────────────────────────────────

CREATE TABLE payouts (
    id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    payout_number   VARCHAR(50)   NOT NULL UNIQUE,

    party_type      VARCHAR(20)   NOT NULL,   -- DRIVER | VENDOR
    party_id        UUID          NOT NULL,

    period_from     DATE          NOT NULL,
    period_to       DATE          NOT NULL,

    order_count     INT           NOT NULL DEFAULT 0,
    gross_amount    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    deductions      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    net_amount      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    currency        VARCHAR(3)    NOT NULL DEFAULT 'SAR',

    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    -- PENDING | APPROVED | PAID | CANCELLED

    payment_method  VARCHAR(30),   -- BANK_TRANSFER | WALLET | CHEQUE
    payment_ref     VARCHAR(200),  -- bank reference

    approved_by     UUID,
    approved_at     TIMESTAMP,
    paid_at         TIMESTAMP,
    notes           TEXT,

    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_payout_status CHECK (status IN ('PENDING','APPROVED','PAID','CANCELLED')),
    CONSTRAINT chk_payout_party  CHECK (party_type IN ('DRIVER','VENDOR'))
);

CREATE INDEX idx_payout_party  ON payouts(party_type, party_id);
CREATE INDEX idx_payout_status ON payouts(status);
CREATE INDEX idx_payout_period ON payouts(period_from, period_to);

CREATE TRIGGER trg_payout_updated_at
    BEFORE UPDATE ON payouts FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- ──────────────────────────────────────────────────────────────────

CREATE TABLE invoices (
    id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_number  VARCHAR(50)   NOT NULL UNIQUE,

    store_id        UUID          NOT NULL,
    store_code      VARCHAR(50),

    period_from     DATE          NOT NULL,
    period_to       DATE          NOT NULL,

    order_count     INT           NOT NULL DEFAULT 0,
    subtotal        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    vat_amount      DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_amount    DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    currency        VARCHAR(3)    NOT NULL DEFAULT 'SAR',

    status          VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    -- DRAFT | ISSUED | PAID | OVERDUE | CANCELLED | DISPUTED

    due_date        DATE,
    paid_at         TIMESTAMP,
    payment_ref     VARCHAR(200),
    notes           TEXT,

    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_invoice_status CHECK (status IN (
        'DRAFT','ISSUED','PAID','OVERDUE','CANCELLED','DISPUTED'
    ))
);

CREATE INDEX idx_invoice_store  ON invoices(store_id);
CREATE INDEX idx_invoice_status ON invoices(status);
CREATE INDEX idx_invoice_period ON invoices(period_from, period_to);

CREATE TRIGGER trg_invoice_updated_at
    BEFORE UPDATE ON invoices FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
