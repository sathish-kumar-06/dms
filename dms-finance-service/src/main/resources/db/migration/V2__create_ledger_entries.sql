-- ─────────────────────────────────────────────────────────────────
-- V2: ledger_entries
-- Immutable double-entry ledger.
-- Every financial movement produces two rows: DEBIT + CREDIT.
-- account_type:
--   COD_RECEIVABLE   — cash the driver holds on behalf of DMS
--   DMS_REVENUE      — delivery fee earned by DMS
--   DRIVER_PAYABLE   — amount owed to own driver
--   VENDOR_PAYABLE   — amount owed to vendor
--   STORE_RECEIVABLE — delivery fee billed to store
--   VAT_PAYABLE      — VAT collected
--   SETTLEMENT       — a payout/settlement clearing entry
-- ─────────────────────────────────────────────────────────────────

CREATE TABLE ledger_entries (
    id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id        UUID,
    tracking_code   VARCHAR(50),

    entry_type      VARCHAR(30)   NOT NULL,
    -- DELIVERY_REVENUE | COD_COLLECTED | COD_REMITTED | DRIVER_COMMISSION
    -- | VENDOR_INVOICE | STORE_INVOICE | RECONCILIATION | ADJUSTMENT

    account_type    VARCHAR(30)   NOT NULL,
    direction       VARCHAR(6)    NOT NULL,   -- DEBIT | CREDIT
    amount          DECIMAL(12,2) NOT NULL,
    currency        VARCHAR(3)    NOT NULL DEFAULT 'SAR',

    -- Who this affects
    party_type      VARCHAR(20),   -- DRIVER | VENDOR | STORE | DMS
    party_id        UUID,

    -- Batch references
    payout_id       UUID,
    invoice_id      UUID,
    reconciliation_batch_id UUID,

    description     TEXT,
    occurred_at     TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_direction   CHECK (direction IN ('DEBIT','CREDIT')),
    CONSTRAINT chk_amount_pos  CHECK (amount >= 0),
    CONSTRAINT chk_entry_type  CHECK (entry_type IN (
        'DELIVERY_REVENUE','COD_COLLECTED','COD_REMITTED',
        'DRIVER_COMMISSION','VENDOR_INVOICE','STORE_INVOICE',
        'RECONCILIATION','ADJUSTMENT'
    ))
);

CREATE INDEX idx_le_order_id   ON ledger_entries(order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_le_party      ON ledger_entries(party_type, party_id) WHERE party_id IS NOT NULL;
CREATE INDEX idx_le_entry_type ON ledger_entries(entry_type);
CREATE INDEX idx_le_payout     ON ledger_entries(payout_id) WHERE payout_id IS NOT NULL;
CREATE INDEX idx_le_occurred   ON ledger_entries(occurred_at DESC);
