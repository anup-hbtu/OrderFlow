ALTER TABLE inventory.inventory_reservations
ADD CONSTRAINT uk_reservation_order_product
UNIQUE (order_id, product_id);