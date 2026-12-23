-- Composite B-Tree indexes tailored to dining hall search patterns and stable id DESC pagination
CREATE INDEX idx_orders_centre_date_status_id
    ON orders (centre_id, meal_date, status, id DESC);

CREATE INDEX idx_orders_centre_phone_id
    ON orders (centre_id, phone_number, id DESC);

CREATE INDEX idx_orders_centre_status_id
    ON orders (centre_id, status, id DESC);

CREATE INDEX idx_orders_centre_id
    ON orders (centre_id, id DESC);
