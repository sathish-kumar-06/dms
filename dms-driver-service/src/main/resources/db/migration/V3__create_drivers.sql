-- ─────────────────────────────────────────────────────────
-- V3: Create drivers table
-- ─────────────────────────────────────────────────────────

CREATE TABLE drivers (
    id                      UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID         UNIQUE,          -- link to auth-service (own drivers only)
    vendor_id               UUID         REFERENCES vendors(id),  -- NULL = own driver
    driver_code             VARCHAR(50)  NOT NULL UNIQUE,
    driver_type             VARCHAR(20)  NOT NULL DEFAULT 'OWN_DRIVER',

    -- Personal info
    full_name               VARCHAR(200) NOT NULL,
    full_name_ar            VARCHAR(200),
    phone                   VARCHAR(30)  NOT NULL UNIQUE,
    phone_alt               VARCHAR(30),
    email                   VARCHAR(150),
    national_id             VARCHAR(50),
    date_of_birth           DATE,
    profile_photo_url       VARCHAR(500),

    -- License & Docs
    license_number          VARCHAR(50),
    license_expiry          DATE,
    license_type            VARCHAR(20),
    iqama_number            VARCHAR(50),
    iqama_expiry            DATE,

    -- Assignment
    default_vehicle_id      UUID         REFERENCES vehicles(id),
    default_zone_id         UUID,        -- logical ref to store-service
    city                    VARCHAR(100),

    -- Availability & Status
    availability_status     VARCHAR(20)  NOT NULL DEFAULT 'OFFLINE',
    driver_status           VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    current_order_id        UUID,        -- logical ref — which order they're on
    active_order_count      INT          NOT NULL DEFAULT 0,
    max_concurrent_orders   INT          NOT NULL DEFAULT 1,

    -- Performance
    total_deliveries        INT          NOT NULL DEFAULT 0,
    successful_deliveries   INT          NOT NULL DEFAULT 0,
    failed_deliveries       INT          NOT NULL DEFAULT 0,
    avg_rating              DECIMAL(3,2) DEFAULT 0.00,
    rating_count            INT          NOT NULL DEFAULT 0,

    -- Shift tracking
    shift_start_at          TIMESTAMP,
    shift_end_at            TIMESTAMP,
    last_active_at          TIMESTAMP,

    created_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    created_by              UUID,

    CONSTRAINT chk_driver_type         CHECK (driver_type IN ('OWN_DRIVER','VENDOR_DRIVER')),
    CONSTRAINT chk_availability_status CHECK (availability_status IN ('ONLINE','OFFLINE','BUSY','ON_BREAK')),
    CONSTRAINT chk_driver_status       CHECK (driver_status IN ('ACTIVE','INACTIVE','SUSPENDED','ON_LEAVE'))
);

CREATE INDEX idx_drivers_driver_code    ON drivers(driver_code);
CREATE INDEX idx_drivers_phone          ON drivers(phone);
CREATE INDEX idx_drivers_vendor_id      ON drivers(vendor_id) WHERE vendor_id IS NOT NULL;
CREATE INDEX idx_drivers_user_id        ON drivers(user_id) WHERE user_id IS NOT NULL;
CREATE INDEX idx_drivers_avail_status   ON drivers(availability_status);
CREATE INDEX idx_drivers_driver_status  ON drivers(driver_status);
CREATE INDEX idx_drivers_city           ON drivers(city);
CREATE INDEX idx_drivers_zone_id        ON drivers(default_zone_id) WHERE default_zone_id IS NOT NULL;
CREATE INDEX idx_drivers_online_city    ON drivers(city, availability_status)
    WHERE availability_status = 'ONLINE';

CREATE TRIGGER trg_drivers_updated_at
    BEFORE UPDATE ON drivers FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
