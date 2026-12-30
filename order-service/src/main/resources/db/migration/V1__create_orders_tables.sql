
-- Create Order Service schema
CREATE SCHEMA IF NOT EXISTS orders;

-- Main orders table
CREATE TABLE orders.orders (
    id UUID PRIMARY KEY,
    customer_id UUID NOT NULL,
    status VARCHAR(30) NOT NULL,
    total_amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_orders_status
        CHECK (status IN ('PENDING', 'CONFIRMED', 'FAILED', 'CANCELLED')),

    CONSTRAINT chk_orders_total_amount
        CHECK (total_amount >= 0)
);

-- Order items table
CREATE TABLE orders.order_items (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    product_id UUID NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    unit_price NUMERIC(19, 2) NOT NULL,
    quantity INTEGER NOT NULL,
    subtotal NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id)
        REFERENCES orders.orders(id),

    CONSTRAINT chk_order_items_unit_price
        CHECK (unit_price >= 0),

    CONSTRAINT chk_order_items_quantity
        CHECK (quantity > 0),

    CONSTRAINT chk_order_items_subtotal
        CHECK (subtotal >= 0)
);

-- Indexes
CREATE INDEX idx_orders_customer_id
    ON orders.orders(customer_id);

CREATE INDEX idx_orders_status
    ON orders.orders(status);

CREATE INDEX idx_orders_created_at
    ON orders.orders(created_at);

CREATE INDEX idx_order_items_order_id
    ON orders.order_items(order_id);

CREATE INDEX idx_order_items_product_id
    ON orders.order_items(product_id);
