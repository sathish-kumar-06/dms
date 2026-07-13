-- ─────────────────────────────────────────────────────────
-- V2: Create stores table
-- ─────────────────────────────────────────────────────────

CREATE TABLE stores (
    id                      UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    store_code              VARCHAR(50)   NOT NULL UNIQUE,
    store_name              VARCHAR(200)  NOT NULL,
    store_name_ar           VARCHAR(200),
    store_type              VARCHAR(50)   NOT NULL DEFAULT 'BRANCH',
    status                  VARCHAR(30)   NOT NULL DEFAULT 'ACTIVE',
    zone_id                 UUID          NOT NULL REFERENCES zones(id),

    -- Address
    address_line1           VARCHAR(255)  NOT NULL,
    address_line2           VARCHAR(255),
    city                    VARCHAR(100)  NOT NULL,
    state                   VARCHAR(100),
    country                 VARCHAR(10)   NOT NULL DEFAULT 'SA',
    postal_code             VARCHAR(20),
    latitude                DECIMAL(10,8),
    longitude               DECIMAL(11,8),

    -- Contact
    primary_contact_name    VARCHAR(150),
    contact_phone           VARCHAR(30),
    contact_email           VARCHAR(150),

    -- Operations
    opening_time            TIME,
    closing_time            TIME,
    working_days            VARCHAR(10)[],
    avg_prep_time_minutes   INT           NOT NULL DEFAULT 15,
    max_daily_orders        INT           NOT NULL DEFAULT 200,

    created_at              TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_store_type   CHECK (store_type IN ('BRANCH','WAREHOUSE','DARK_STORE','PICKUP_POINT')),
    CONSTRAINT chk_store_status CHECK (status IN ('ACTIVE','INACTIVE','SUSPENDED','UNDER_MAINTENANCE'))
);

CREATE INDEX idx_stores_code     ON stores(store_code);
CREATE INDEX idx_stores_zone_id  ON stores(zone_id);
CREATE INDEX idx_stores_status   ON stores(status);
CREATE INDEX idx_stores_city     ON stores(city);

CREATE TRIGGER trg_stores_updated_at
    BEFORE UPDATE ON stores
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- Seed stores
INSERT INTO stores (
    store_code, store_name, store_name_ar, store_type, status,
    zone_id, address_line1, city, country,
    latitude, longitude, avg_prep_time_minutes, max_daily_orders
)
SELECT
    'STR-RUH-001', 'Riyadh North Main Branch', 'فرع شمال الرياض الرئيسي',
    'BRANCH', 'ACTIVE',
    id, 'King Fahd Road, Al Olaya', 'Riyadh', 'SA',
    24.7136, 46.6753, 15, 300
FROM zones WHERE zone_code = 'RUH-NORTH';

INSERT INTO stores (
    store_code, store_name, store_name_ar, store_type, status,
    zone_id, address_line1, city, country,
    latitude, longitude, avg_prep_time_minutes, max_daily_orders
)
SELECT
    'STR-JED-001', 'Jeddah North Branch', 'فرع شمال جدة',
    'BRANCH', 'ACTIVE',
    id, 'Prince Mohammed Bin Abdulaziz Rd', 'Jeddah', 'SA',
    21.5433, 39.1728, 20, 250
FROM zones WHERE zone_code = 'JED-NORTH';
