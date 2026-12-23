CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    sku VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    price NUMERIC(10,2) NOT NULL CHECK (price > 0),
    category VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_products_category ON products (category);
CREATE INDEX idx_products_name ON products (name);
