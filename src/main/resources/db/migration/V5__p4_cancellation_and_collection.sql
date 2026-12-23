ALTER TABLE orders
    ADD COLUMN cancelled_at TIMESTAMP WITH TIME ZONE NULL;

ALTER TABLE orders
    ADD COLUMN cancellation_reason VARCHAR(255) NULL;

CREATE INDEX idx_orders_centre_status_created_at
    ON orders (centre_id, status, created_at);
