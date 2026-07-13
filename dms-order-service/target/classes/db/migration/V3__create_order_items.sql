-- ─────────────────────────────────────────────────────────
-- V3: Create order_items table
-- ─────────────────────────────────────────────────────────

CREATE TABLE order_items (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id    UUID         NOT NULL REFERENCES delivery_orders(id) ON DELETE CASCADE,
    oms_item_id VARCHAR(100),
    sku         VARCHAR(100),
    item_name   VARCHAR(300) NOT NULL,
    quantity    INT          NOT NULL DEFAULT 1,
    unit_price  DECIMAL(12,2),
    total_price DECIMAL(12,2),
    weight_kg   DECIMAL(8,3),
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_items_order_id ON order_items(order_id);
