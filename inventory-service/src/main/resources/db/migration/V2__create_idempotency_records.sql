CREATE TABLE idempotency_records (
    idempotency_key VARCHAR(36) PRIMARY KEY,
    request_hash VARCHAR(64) NOT NULL,
    state VARCHAR(20) NOT NULL,
    failure_status INTEGER,
    failure_code VARCHAR(80),
    reservation_id BIGINT,
    order_id VARCHAR(80),
    product_id BIGINT,
    quantity INTEGER,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_idempotency_expiry ON idempotency_records (expires_at);
