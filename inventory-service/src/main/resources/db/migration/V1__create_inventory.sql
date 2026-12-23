CREATE TABLE inventory (
    product_id BIGINT PRIMARY KEY,
    available_qty INTEGER NOT NULL CHECK (available_qty >= 0),
    reserved_qty INTEGER NOT NULL DEFAULT 0 CHECK (reserved_qty >= 0),
    version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE reservations (
    id BIGSERIAL PRIMARY KEY,
    order_id VARCHAR(80) NOT NULL,
    product_id BIGINT NOT NULL REFERENCES inventory(product_id),
    qty INTEGER NOT NULL CHECK (qty > 0),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE(order_id, product_id)
);
INSERT INTO inventory (product_id, available_qty) SELECT n, 100 FROM generate_series(1, 10000) AS n;
