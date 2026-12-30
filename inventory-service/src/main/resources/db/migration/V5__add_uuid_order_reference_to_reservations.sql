-- Add UUID-based order reference.
ALTER TABLE inventory.inventory_reservations
ADD COLUMN order_uuid UUID;

-- Permit new reservations to use order_uuid
-- without requiring a legacy numeric order_id.
ALTER TABLE inventory.inventory_reservations
ALTER COLUMN order_id DROP NOT NULL;

-- Ensure every reservation has exactly one
-- type of order reference.
ALTER TABLE inventory.inventory_reservations
ADD CONSTRAINT chk_reservation_order_reference
CHECK (
    (order_id IS NOT NULL AND order_uuid IS NULL)
    OR
    (order_id IS NULL AND order_uuid IS NOT NULL)
);

-- Protect UUID-based idempotency.
CREATE UNIQUE INDEX uk_reservation_order_uuid_product
ON inventory.inventory_reservations (order_uuid, product_id);