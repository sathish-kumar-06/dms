-- ─────────────────────────────────────────────────────────
-- V1: Create delivery_orders table
-- ─────────────────────────────────────────────────────────

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE delivery_orders (
    id                      UUID          PRIMARY KEY DEFAULT gen_random_uuid(),

    -- OMS References
    oms_order_id            VARCHAR(100)  NOT NULL UNIQUE,
    oms_order_ref           VARCHAR(100),
    tracking_code           VARCHAR(50)   NOT NULL UNIQUE,
    tracking_url            VARCHAR(500),

    -- Store (logical ref to store-service)
    store_id                UUID          NOT NULL,
    store_code              VARCHAR(50)   NOT NULL,

    -- Invoice (snapshot from OMS — OMS owns source of truth)
    invoice_number          VARCHAR(100),
    invoice_date            DATE,
    invoice_amount          DECIMAL(12,2),
    tax_amount              DECIMAL(12,2),
    total_amount            DECIMAL(12,2),
    currency                VARCHAR(5)    NOT NULL DEFAULT 'SAR',
    invoice_pdf_url         VARCHAR(500),

    -- Customer
    customer_name           VARCHAR(200)  NOT NULL,
    customer_phone          VARCHAR(30)   NOT NULL,
    customer_phone_alt      VARCHAR(30),
    customer_email          VARCHAR(150),

    -- Delivery Address
    delivery_address_line1  VARCHAR(300)  NOT NULL,
    delivery_address_line2  VARCHAR(300),
    delivery_city           VARCHAR(100)  NOT NULL,
    delivery_state          VARCHAR(100),
    delivery_country        VARCHAR(10)   NOT NULL DEFAULT 'SA',
    delivery_postal_code    VARCHAR(20),
    delivery_latitude       DECIMAL(10,8),
    delivery_longitude      DECIMAL(11,8),
    delivery_address_notes  TEXT,

    -- Order Classification
    order_type              VARCHAR(20)   NOT NULL DEFAULT 'STANDARD',
    priority                VARCHAR(20)   NOT NULL DEFAULT 'NORMAL',
    payment_type            VARCHAR(20)   NOT NULL DEFAULT 'PREPAID',
    cod_amount              DECIMAL(12,2),
    special_instructions    TEXT,

    -- Package
    package_type            VARCHAR(30),
    package_weight_kg       DECIMAL(8,3),
    package_length_cm       DECIMAL(8,2),
    package_width_cm        DECIMAL(8,2),
    package_height_cm       DECIMAL(8,2),
    package_count           INT           NOT NULL DEFAULT 1,
    is_fragile              BOOLEAN       NOT NULL DEFAULT FALSE,
    requires_refrigeration  BOOLEAN       NOT NULL DEFAULT FALSE,

    -- Driver Assignment (logical refs to driver-service)
    driver_id               UUID,
    driver_type             VARCHAR(20),
    vendor_id               UUID,
    vehicle_id              UUID,
    dispatch_method         VARCHAR(20)   DEFAULT 'AUTO',

    -- Scheduling & SLA
    scheduled_delivery_at   TIMESTAMP,
    delivery_window_start   TIMESTAMP,
    delivery_window_end     TIMESTAMP,
    estimated_delivery_at   TIMESTAMP,
    actual_pickup_at        TIMESTAMP,
    actual_delivery_at      TIMESTAMP,
    sla_hours               INT           NOT NULL DEFAULT 24,
    sla_breach_at           TIMESTAMP,
    is_sla_breached         BOOLEAN       NOT NULL DEFAULT FALSE,

    -- Status
    status                  VARCHAR(30)   NOT NULL DEFAULT 'OMS_RECEIVED',
    previous_status         VARCHAR(30),
    failure_reason          VARCHAR(200),
    failure_notes           TEXT,
    retry_count             INT           NOT NULL DEFAULT 0,
    max_retries             INT           NOT NULL DEFAULT 3,

    -- Audit
    created_at              TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP     NOT NULL DEFAULT NOW(),
    created_by              VARCHAR(100),

    CONSTRAINT chk_order_type     CHECK (order_type IN ('STANDARD','EXPRESS','SCHEDULED','SAME_DAY')),
    CONSTRAINT chk_priority       CHECK (priority IN ('LOW','NORMAL','HIGH','CRITICAL')),
    CONSTRAINT chk_payment_type   CHECK (payment_type IN ('PREPAID','COD','ONLINE')),
    CONSTRAINT chk_dispatch_method CHECK (dispatch_method IN ('AUTO','MANUAL','BROADCAST')),
    CONSTRAINT chk_order_status   CHECK (status IN (
        'OMS_RECEIVED','STORE_NOTIFIED','PACKAGE_READY','READY_TO_DISPATCH',
        'DRIVER_ASSIGNED','DRIVER_ACCEPTED','PICKUP_IN_PROGRESS','PICKED_UP',
        'IN_TRANSIT','NEAR_DESTINATION','DELIVERED','DELIVERY_FAILED',
        'RESCHEDULED','CANCELLED','RETURNED_TO_STORE'
    ))
);

-- Indexes — tuned for the most common query patterns
CREATE INDEX idx_orders_oms_order_id       ON delivery_orders(oms_order_id);
CREATE INDEX idx_orders_tracking_code      ON delivery_orders(tracking_code);
CREATE INDEX idx_orders_store_id           ON delivery_orders(store_id);
CREATE INDEX idx_orders_store_code         ON delivery_orders(store_code);
CREATE INDEX idx_orders_driver_id          ON delivery_orders(driver_id) WHERE driver_id IS NOT NULL;
CREATE INDEX idx_orders_status             ON delivery_orders(status);
CREATE INDEX idx_orders_created_at         ON delivery_orders(created_at DESC);
CREATE INDEX idx_orders_sla_breach         ON delivery_orders(sla_breach_at)
    WHERE is_sla_breached = FALSE AND sla_breach_at IS NOT NULL;
CREATE INDEX idx_orders_store_status       ON delivery_orders(store_id, status);
CREATE INDEX idx_orders_driver_status      ON delivery_orders(driver_id, status)
    WHERE driver_id IS NOT NULL;
CREATE INDEX idx_orders_customer_phone     ON delivery_orders(customer_phone);
CREATE INDEX idx_orders_payment_cod        ON delivery_orders(payment_type, status)
    WHERE payment_type = 'COD';

-- Auto-update updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ language 'plpgsql';

CREATE TRIGGER trg_orders_updated_at
    BEFORE UPDATE ON delivery_orders FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
