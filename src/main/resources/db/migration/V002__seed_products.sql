insert into products (id, sku, name, description, price, status, version, updated_at)
select
    ('00000000-0000-0000-0000-' || lpad(i::text, 12, '0'))::uuid,
    'sku-' || lpad(i::text, 4, '0'),
    'Product ' || i,
    'Demo product used for cache-vicissitudes load scenarios',
    (10 + i / 10.0)::numeric(19, 2),
    'ACTIVE',
    1,
    now()
from generate_series(1, 1000) as s(i);

insert into product_prices (id, product_id, currency, amount, version, updated_at)
select
    gen_random_uuid(),
    id,
    'USD',
    price,
    1,
    updated_at
from products;

insert into product_inventory (id, product_id, available_qty, reserved_qty, version, updated_at)
select
    gen_random_uuid(),
    id,
    1000,
    0,
    1,
    updated_at
from products;
