-- ─────────────────────────────────────────────────────────
-- V1: Create oms_incoming_orders table
-- ─────────────────────────────────────────────────────────

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE oms_incoming_orders (
    id                  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    oms_order_id        VARCHAR(100) NOT NULL UNIQUE,
    oms_order_ref       VARCHAR(100),
    store_code          VARCHAR(50)  NOT NULL,
    raw_payload         JSONB        NOT NULL,
    mapping_status      VARCHAR(30)  NOT NULL DEFAULT 'PENDING',
    dms_order_id        UUID,
    mapping_error       TEXT,
    oms_source_ip       VARCHAR(45),
    api_version         VARCHAR(10),
    received_at         TIMESTAMP    NOT NULL DEFAULT NOW(),
    mapped_at           TIMESTAMP,

    CONSTRAINT chk_mapping_status CHECK (mapping_status IN (
        'PENDING', 'MAPPED', 'FAILED', 'DUPLICATE'
    ))
);

CREATE INDEX idx_oms_incoming_oms_order_id   ON oms_incoming_orders(oms_order_id);
CREATE INDEX idx_oms_incoming_store_code     ON oms_incoming_orders(store_code);
CREATE INDEX idx_oms_incoming_mapping_status ON oms_incoming_orders(mapping_status);
CREATE INDEX idx_oms_incoming_received_at    ON oms_incoming_orders(received_at DESC);
CREATE INDEX idx_oms_incoming_dms_order_id   ON oms_incoming_orders(dms_order_id)
    WHERE dms_order_id IS NOT NULL;
