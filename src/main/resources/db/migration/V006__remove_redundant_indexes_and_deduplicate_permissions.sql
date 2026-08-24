delete from account_permissions
where id in (
    select id
    from (
        select
            id,
            row_number() over (
                partition by account_id, user_id, tenant_id, role
                order by granted_at, id
            ) as duplicate_number
        from account_permissions
    ) duplicates
    where duplicate_number > 1
);

drop index if exists idx_products_sku;
drop index if exists idx_account_permissions_account_user_tenant;

alter table account_permissions
    add constraint account_permissions_scope_unique
    unique (account_id, user_id, tenant_id, role);
