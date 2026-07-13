-- ─────────────────────────────────────────────────────────────────
-- V4: reconciliation_batches
-- Each daily reconciliation run produces one batch row.
-- ─────────────────────────────────────────────────────────────────

CREATE TABLE reconciliation_batches (
    id                  UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    batch_number        VARCHAR(50)   NOT NULL UNIQUE,

    period_from         DATE          NOT NULL,
    period_to           DATE          NOT NULL,

    total_orders        INT           NOT NULL DEFAULT 0,
    total_cod_expected  DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_cod_collected DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_cod_variance  DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_dms_revenue   DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_driver_payout DECIMAL(12,2) NOT NULL DEFAULT 0.00,

    status              VARCHAR(20)   NOT NULL DEFAULT 'RUNNING',
    -- RUNNING | COMPLETED | COMPLETED_WITH_VARIANCE | FAILED

    run_at              TIMESTAMP     NOT NULL DEFAULT NOW(),
    completed_at        TIMESTAMP,
    notes               TEXT,

    CONSTRAINT chk_rec_status CHECK (status IN (
        'RUNNING','COMPLETED','COMPLETED_WITH_VARIANCE','FAILED'
    ))
);

CREATE INDEX idx_rec_period ON reconciliation_batches(period_from, period_to);
CREATE INDEX idx_rec_status ON reconciliation_batches(status);
