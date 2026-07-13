-- ─────────────────────────────────────────────────────────
-- V1: Create zones table
-- ─────────────────────────────────────────────────────────

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE zones (
    id                      UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    zone_code               VARCHAR(30)  NOT NULL UNIQUE,
    zone_name               VARCHAR(150) NOT NULL,
    zone_name_ar            VARCHAR(150),
    city                    VARCHAR(100) NOT NULL,
    country                 VARCHAR(10)  NOT NULL DEFAULT 'SA',
    polygon_coordinates     JSONB,
    center_latitude         DECIMAL(10,8),
    center_longitude        DECIMAL(11,8),
    is_active               BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_zones_code      ON zones(zone_code);
CREATE INDEX idx_zones_city      ON zones(city);
CREATE INDEX idx_zones_active    ON zones(is_active);

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER trg_zones_updated_at
    BEFORE UPDATE ON zones
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- Seed zones
INSERT INTO zones (zone_code, zone_name, zone_name_ar, city, country, is_active) VALUES
('RUH-NORTH', 'Riyadh North',       'شمال الرياض',   'Riyadh', 'SA', TRUE),
('RUH-SOUTH', 'Riyadh South',       'جنوب الرياض',   'Riyadh', 'SA', TRUE),
('RUH-EAST',  'Riyadh East',        'شرق الرياض',    'Riyadh', 'SA', TRUE),
('RUH-WEST',  'Riyadh West',        'غرب الرياض',    'Riyadh', 'SA', TRUE),
('JED-NORTH', 'Jeddah North',       'شمال جدة',      'Jeddah', 'SA', TRUE),
('JED-SOUTH', 'Jeddah South',       'جنوب جدة',      'Jeddah', 'SA', TRUE),
('DMM-ZONE1', 'Dammam Zone 1',      'منطقة الدمام 1', 'Dammam','SA', TRUE);
