create table cache_invalidation_outbox (
    id uuid primary key,
    cache_name varchar(128) not null,
    cache_key varchar(512) not null,
    generation bigint,
    created_at timestamptz not null,
    processed_at timestamptz,
    attempts integer not null default 0,
    last_error text
);

create index idx_cache_invalidation_outbox_pending
    on cache_invalidation_outbox (created_at)
    where processed_at is null;
