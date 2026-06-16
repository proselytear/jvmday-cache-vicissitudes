insert into accounts (id, tenant_id, owner_user_id, balance, status, version, updated_at)
values
    ('11111111-1111-1111-1111-111111111111', 'tenant-1', 'user-a', 125000.00, 'ACTIVE', 1, now());

insert into account_permissions (id, account_id, user_id, tenant_id, role, granted_at)
values
    (gen_random_uuid(), '11111111-1111-1111-1111-111111111111', 'user-a', 'tenant-1', 'MANAGER', now());
