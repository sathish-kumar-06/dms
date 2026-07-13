-- ─────────────────────────────────────────────────────────
-- V1: Create users table
-- ─────────────────────────────────────────────────────────

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE users (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email                   VARCHAR(150) NOT NULL UNIQUE,
    phone                   VARCHAR(30)  NOT NULL UNIQUE,
    password_hash           TEXT         NOT NULL,
    first_name              VARCHAR(100) NOT NULL,
    last_name               VARCHAR(100) NOT NULL,
    role                    VARCHAR(50)  NOT NULL,
    profile_photo_url       VARCHAR(500),
    preferred_language      VARCHAR(5)   NOT NULL DEFAULT 'EN',
    is_active               BOOLEAN      NOT NULL DEFAULT TRUE,
    email_verified          BOOLEAN      NOT NULL DEFAULT FALSE,
    last_login_at           TIMESTAMP,
    password_changed_at     TIMESTAMP,
    created_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    created_by              UUID,

    CONSTRAINT chk_user_role CHECK (role IN (
        'SUPER_ADMIN',
        'ADMIN',
        'DISPATCHER',
        'STORE_MANAGER',
        'STORE_STAFF',
        'DRIVER',
        'FINANCE',
        'VENDOR_ADMIN'
    ))
);

-- Indexes
CREATE INDEX idx_users_email    ON users(email);
CREATE INDEX idx_users_phone    ON users(phone);
CREATE INDEX idx_users_role     ON users(role);
CREATE INDEX idx_users_active   ON users(is_active);

-- Trigger: auto-update updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Seed default SUPER_ADMIN
INSERT INTO users (
    id, email, phone, password_hash,
    first_name, last_name, role,
    is_active, email_verified, created_at, updated_at
) VALUES (
    gen_random_uuid(),
    'superadmin@dms.com',
    '+966500000000',
    -- Default password: Admin@1234  (change immediately in production!)
    '$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQyCjPbL9tqJAbtkFG/sWMwHu',
    'Super', 'Admin', 'SUPER_ADMIN',
    TRUE, TRUE, NOW(), NOW()
);
