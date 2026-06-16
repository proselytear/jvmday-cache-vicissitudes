create index idx_products_sku on products(sku);
create index idx_products_updated_at on products(updated_at);
create index idx_accounts_tenant_id on accounts(tenant_id);
create index idx_account_permissions_account_user_tenant on account_permissions(account_id, user_id, tenant_id);
