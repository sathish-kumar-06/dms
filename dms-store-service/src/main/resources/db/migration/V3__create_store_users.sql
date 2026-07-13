-- ─────────────────────────────────────────────────────────
-- V3: Create store_users table
-- Cross-service ref: user_id → Auth Service users table
-- ─────────────────────────────────────────────────────────

CREATE TABLE store_users (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    store_id        UUID        NOT NULL REFERENCES stores(id) ON DELETE CASCADE,
    user_id         UUID        NOT NULL,   -- logical ref to Auth Service users.id
    role            VARCHAR(30) NOT NULL,
    is_active       BOOLEAN     NOT NULL DEFAULT TRUE,
    assigned_at     TIMESTAMP   NOT NULL DEFAULT NOW(),
    assigned_by     UUID,

    UNIQUE (store_id, user_id),

    CONSTRAINT chk_store_user_role CHECK (role IN ('STORE_MANAGER','STORE_STAFF'))
);

CREATE INDEX idx_store_users_store_id  ON store_users(store_id);
CREATE INDEX idx_store_users_user_id   ON store_users(user_id);
CREATE INDEX idx_store_users_active    ON store_users(is_active);
