create extension if not exists pgcrypto;

create table products (
    id uuid primary key,
    sku varchar(128) not null unique,
    name varchar(255) not null,
    description text not null,
    price numeric(19, 2) not null,
    status varchar(32) not null,
    version bigint not null,
    updated_at timestamptz not null
);

create table product_prices (
    id uuid primary key,
    product_id uuid not null references products(id),
    currency varchar(3) not null,
    amount numeric(19, 2) not null,
    version bigint not null,
    updated_at timestamptz not null
);

create table product_inventory (
    id uuid primary key,
    product_id uuid not null references products(id),
    available_qty integer not null,
    reserved_qty integer not null,
    version bigint not null,
    updated_at timestamptz not null
);

create table accounts (
    id uuid primary key,
    tenant_id varchar(64) not null,
    owner_user_id varchar(64) not null,
    balance numeric(19, 2) not null,
    status varchar(32) not null,
    version bigint not null,
    updated_at timestamptz not null
);

create table account_permissions (
    id uuid primary key,
    account_id uuid not null references accounts(id),
    user_id varchar(64) not null,
    tenant_id varchar(64) not null,
    role varchar(64) not null,
    granted_at timestamptz not null
);

create table audit_events (
    id uuid primary key,
    event_type varchar(128) not null,
    aggregate_type varchar(128) not null,
    aggregate_id uuid,
    payload jsonb not null,
    created_at timestamptz not null
);

create table demo_state (
    id varchar(64) primary key,
    payload jsonb not null,
    updated_at timestamptz not null
);

create table demo_fault_config (
    id varchar(64) primary key,
    payload jsonb not null,
    updated_at timestamptz not null
);
