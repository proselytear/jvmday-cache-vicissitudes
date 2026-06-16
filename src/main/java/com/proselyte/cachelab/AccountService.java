package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import jakarta.transaction.Transactional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class AccountService {
    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final String ACCOUNT_VIEW = "account-view";

    private final AccountRepository accounts;
    private final AccountPermissionRepository permissions;
    private final CacheSupport cache;
    private final DemoStateService state;
    private final DemoMetrics metrics;
    private final DatabaseDelayService delays;

    AccountService(
            AccountRepository accounts,
            AccountPermissionRepository permissions,
            CacheSupport cache,
            DemoStateService state,
            DemoMetrics metrics,
            DatabaseDelayService delays
    ) {
        this.accounts = accounts;
        this.permissions = permissions;
        this.cache = cache;
        this.state = state;
        this.metrics = metrics;
        this.delays = delays;
    }

    Dtos.AccountViewDto getAccount(String userId, String tenantId, String role, UUID accountId) {
        return switch (state.securityMode()) {
            case BUGGY_ACCOUNT_ID_KEY -> getAccountBuggy(userId, tenantId, role, accountId);
            case SAFE_CONTEXT_KEY -> getAccountWithContextKey(userId, tenantId, role, accountId);
            case SAFE_AUTH_BEFORE_CACHE -> getAccountSafe(userId, tenantId, role, accountId);
        };
    }

    private Dtos.AccountViewDto getAccountBuggy(String userId, String tenantId, String role, UUID accountId) {
        String key = accountId.toString();
        Dtos.AccountViewDto cached = cache.get(ACCOUNT_VIEW, key, Dtos.AccountViewDto.class);
        if (cached != null) {
            if (!canAccess(userId, tenantId, role, accountId)) {
                metrics.authMismatch();
                log.warn("auth_mismatch_detected {} {} {} {}",
                        kv("event", "auth_mismatch_detected"),
                        kv("accountId", accountId),
                        kv("userId", userId),
                        kv("tenantId", tenantId),
                        kv("cacheName", ACCOUNT_VIEW));
            }
            return cached;
        }
        // On cache hit this method body is not executed.
        // Therefore authorizationService.checkAccess(...) is not executed either.
        checkAccess(userId, tenantId, role, accountId);
        Dtos.AccountViewDto dto = loadAccount(accountId);
        cache.set(ACCOUNT_VIEW, key, dto, state.accountViewTtl());
        return dto;
    }

    private Dtos.AccountViewDto getAccountSafe(String userId, String tenantId, String role, UUID accountId) {
        checkAccess(userId, tenantId, role, accountId);
        String key = accountId.toString();
        Dtos.AccountViewDto cached = cache.get(ACCOUNT_VIEW, key, Dtos.AccountViewDto.class);
        if (cached != null) {
            return cached;
        }
        Dtos.AccountViewDto dto = loadAccount(accountId);
        cache.set(ACCOUNT_VIEW, key, dto, state.accountViewTtl());
        return dto;
    }

    private Dtos.AccountViewDto getAccountWithContextKey(String userId, String tenantId, String role, UUID accountId) {
        checkAccess(userId, tenantId, role, accountId);
        String key = tenantId + ":" + userId + ":" + role + ":" + accountId;
        Dtos.AccountViewDto cached = cache.get(ACCOUNT_VIEW, key, Dtos.AccountViewDto.class);
        if (cached != null) {
            return cached;
        }
        Dtos.AccountViewDto dto = loadAccount(accountId);
        cache.set(ACCOUNT_VIEW, key, dto, state.accountViewTtl());
        return dto;
    }

    @Transactional
    void grant(UUID accountId, Dtos.PermissionRequest request) {
        permissions.save(new AccountPermission(accountId, request.userId(), request.tenantId(), request.role()));
        cache.evictBestEffort(ACCOUNT_VIEW, accountId.toString());
    }

    @Transactional
    void revoke(UUID accountId, Dtos.PermissionRequest request) {
        permissions.deleteByAccountIdAndUserIdAndTenantId(accountId, request.userId(), request.tenantId());
        cache.evictBestEffort(ACCOUNT_VIEW, accountId.toString());
    }

    private Dtos.AccountViewDto loadAccount(UUID accountId) {
        delays.delayInJdbcPath(state.accountDbDelayMs());
        Account account = accounts.findById(accountId).orElseThrow(AccountNotFoundException::new);
        return new Dtos.AccountViewDto(account.id, account.tenantId, account.ownerUserId, account.balance, account.status, account.version, account.updatedAt);
    }

    private void checkAccess(String userId, String tenantId, String role, UUID accountId) {
        if (!canAccess(userId, tenantId, role, accountId)) {
            throw new AccessDeniedForDemoException();
        }
    }

    private boolean canAccess(String userId, String tenantId, String role, UUID accountId) {
        return permissions.existsByAccountIdAndUserIdAndTenantId(accountId, userId, tenantId)
                && ("MANAGER".equals(role) || "OWNER".equals(role));
    }
}

class AccountNotFoundException extends RuntimeException {
}

class AccessDeniedForDemoException extends RuntimeException {
}
