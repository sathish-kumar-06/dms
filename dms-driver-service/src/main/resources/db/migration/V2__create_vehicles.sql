-- ─────────────────────────────────────────────────────────
-- V2: Create vehicles table
-- ─────────────────────────────────────────────────────────

CREATE TABLE vehicles (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    vendor_id           UUID        REFERENCES vendors(id),   -- NULL = owned by DMS
    plate_number        VARCHAR(30) NOT NULL UNIQUE,
    vehicle_type        VARCHAR(30) NOT NULL DEFAULT 'MOTORCYCLE',
    brand               VARCHAR(100),
    model               VARCHAR(100),
    year                INT,
    color               VARCHAR(50),
    max_payload_kg      DECIMAL(8,2),
    has_refrigeration   BOOLEAN     NOT NULL DEFAULT FALSE,
    status              VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    is_active           BOOLEAN     NOT NULL DEFAULT TRUE,
    last_service_date   DATE,
    insurance_expiry    DATE,
    registration_expiry DATE,
    created_at          TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_vehicle_type   CHECK (vehicle_type IN ('MOTORCYCLE','CAR','VAN','TRUCK','BICYCLE')),
    CONSTRAINT chk_vehicle_status CHECK (status IN ('AVAILABLE','IN_USE','MAINTENANCE','INACTIVE'))
);

CREATE INDEX idx_vehicles_vendor_id ON vehicles(vendor_id) WHERE vendor_id IS NOT NULL;
CREATE INDEX idx_vehicles_status    ON vehicles(status);
CREATE INDEX idx_vehicles_type      ON vehicles(vehicle_type);

CREATE TRIGGER trg_vehicles_updated_at
    BEFORE UPDATE ON vehicles FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
