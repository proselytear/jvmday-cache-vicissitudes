package com.proselyte.cachelab;

import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;

@Service
class AccountCacheService {
    static final String ACCOUNT_VIEW = "account-view";
    static final String ACCOUNT_DATA = "account-data";

    private final AccountRepository accounts;
    private final AccountAuthorizationService authorization;
    private final DatabaseDelayService delays;
    private final DemoStateService state;

    AccountCacheService(
            AccountRepository accounts,
            AccountAuthorizationService authorization,
            DatabaseDelayService delays,
            DemoStateService state
    ) {
        this.accounts = accounts;
        this.authorization = authorization;
        this.delays = delays;
        this.state = state;
    }

    @Cacheable(cacheNames = ACCOUNT_VIEW, key = "#accountId")
    public Dtos.AccountViewDto getAccountUnsafe(
            String userId,
            String tenantId,
            String role,
            UUID accountId
    ) {
        authorization.checkAccess(userId, tenantId, role, accountId);
        return loadAccount(accountId);
    }

    @Cacheable(cacheNames = ACCOUNT_DATA, key = "#accountId")
    public Dtos.AccountViewDto getAccountData(UUID accountId) {
        return loadAccount(accountId);
    }

    @Cacheable(
            cacheNames = ACCOUNT_VIEW,
            key = "#tenantId + ':' + #userId + ':' + #role + ':' + #accountId"
    )
    public Dtos.AccountViewDto getAccountWithContextKey(
            String userId,
            String tenantId,
            String role,
            UUID accountId
    ) {
        authorization.checkAccess(userId, tenantId, role, accountId);
        return loadAccount(accountId);
    }

    @Caching(evict = {
            @CacheEvict(
                    cacheNames = ACCOUNT_VIEW,
                    allEntries = true,
                    cacheManager = "immediateCacheManager"
            ),
            @CacheEvict(
                    cacheNames = ACCOUNT_DATA,
                    key = "#accountId",
                    cacheManager = "immediateCacheManager"
            )
    })
    public void evictAfterCommit(UUID accountId) {
        // Вызывающий код запускает метод после фиксации; этот CacheManager удаляет сразу.
    }

    private Dtos.AccountViewDto loadAccount(UUID accountId) {
        delays.delayInJdbcPath(state.accountDbDelayMs());
        Account account = accounts.findById(accountId).orElseThrow(AccountNotFoundException::new);
        return new Dtos.AccountViewDto(
                account.id,
                account.tenantId,
                account.ownerUserId,
                account.balance,
                account.status,
                account.version,
                account.updatedAt
        );
    }
}

@Service
class AccountAuthorizationService {
    private final AccountPermissionRepository permissions;

    AccountAuthorizationService(AccountPermissionRepository permissions) {
        this.permissions = permissions;
    }

    void checkAccess(String userId, String tenantId, String role, UUID accountId) {
        if (!canAccess(userId, tenantId, role, accountId)) {
            throw new AccessDeniedForDemoException();
        }
    }

    boolean canAccess(String userId, String tenantId, String role, UUID accountId) {
        return permissions.existsByAccountIdAndUserIdAndTenantIdAndRole(
                accountId,
                userId,
                tenantId,
                role
        );
    }
}
