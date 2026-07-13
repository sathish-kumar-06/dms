-- ─────────────────────────────────────────────────────────
-- V4: driver_location_history + driver_documents
-- ─────────────────────────────────────────────────────────

-- Persisted GPS pings (Redis holds the live snapshot)
CREATE TABLE driver_location_history (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id   UUID         NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
    order_id    UUID,                   -- which order they were on when this ping was recorded
    latitude    DECIMAL(10,8) NOT NULL,
    longitude   DECIMAL(11,8) NOT NULL,
    accuracy_m  DECIMAL(6,2),           -- GPS accuracy in metres
    speed_kmh   DECIMAL(6,2),
    heading     DECIMAL(5,2),           -- 0-360 degrees
    recorded_at TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_loc_history_driver_id    ON driver_location_history(driver_id);
CREATE INDEX idx_loc_history_order_id     ON driver_location_history(order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_loc_history_recorded_at  ON driver_location_history(driver_id, recorded_at DESC);

-- Supporting documents (license scans, insurance, etc.)
CREATE TABLE driver_documents (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id       UUID        NOT NULL REFERENCES drivers(id) ON DELETE CASCADE,
    document_type   VARCHAR(50) NOT NULL,
    document_url    VARCHAR(500) NOT NULL,
    expiry_date     DATE,
    is_verified     BOOLEAN     NOT NULL DEFAULT FALSE,
    verified_by     UUID,
    verified_at     TIMESTAMP,
    uploaded_at     TIMESTAMP   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_doc_type CHECK (document_type IN (
        'NATIONAL_ID','IQAMA','DRIVING_LICENSE','VEHICLE_REGISTRATION',
        'VEHICLE_INSURANCE','PROFILE_PHOTO','CONTRACT','OTHER'
    ))
);

CREATE INDEX idx_docs_driver_id ON driver_documents(driver_id);
CREATE INDEX idx_docs_type      ON driver_documents(document_type);
