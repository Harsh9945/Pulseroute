INSERT INTO products (sku, name, description, price, category, created_at, updated_at)
SELECT 'SKU-' || lpad(n::text, 5, '0'),
       'Product ' || n,
       'PulseRoute sample catalog item ' || n,
       (1 + (n % 99900) / 100.0)::numeric(10,2),
       CASE n % 5 WHEN 0 THEN 'books' WHEN 1 THEN 'home' WHEN 2 THEN 'electronics' WHEN 3 THEN 'sports' ELSE 'office' END,
       now(), now()
FROM generate_series(1, 10000) AS n;
