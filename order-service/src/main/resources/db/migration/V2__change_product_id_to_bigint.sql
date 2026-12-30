
-- V2: Change Product Service ID from UUID to BIGINT.
-- Safe because orders.order_items currently contains zero rows.

DROP INDEX IF EXISTS orders.idx_order_items_product_id;

ALTER TABLE orders.order_items
    DROP COLUMN product_id;

ALTER TABLE orders.order_items
    ADD COLUMN product_id BIGINT NOT NULL;

CREATE INDEX idx_order_items_product_id
    ON orders.order_items(product_id);
