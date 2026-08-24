package com.proselyte.cachelab;

import static net.logstash.logback.argument.StructuredArguments.kv;

import jakarta.transaction.Transactional;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
class AccountService {
    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    private final AccountPermissionRepository permissions;
    private final AccountAuthorizationService authorization;
    private final AccountCacheService cachedAccounts;
    private final DemoStateService state;
    private final DemoMetrics metrics;

    AccountService(
            AccountPermissionRepository permissions,
            AccountAuthorizationService authorization,
            AccountCacheService cachedAccounts,
            DemoStateService state,
            DemoMetrics metrics
    ) {
        this.permissions = permissions;
        this.authorization = authorization;
        this.cachedAccounts = cachedAccounts;
        this.state = state;
        this.metrics = metrics;
    }

    Dtos.AccountViewDto getAccount(String userId, String tenantId, String role, UUID accountId) {
        String normalizedRole = normalizeRole(role);
        return switch (state.securityMode()) {
            case BUGGY_ACCOUNT_ID_KEY -> getAccountBuggy(userId, tenantId, normalizedRole, accountId);
            case SAFE_CONTEXT_KEY -> getAccountWithContextKey(userId, tenantId, normalizedRole, accountId);
            case SAFE_AUTH_BEFORE_CACHE -> getAccountSafe(userId, tenantId, normalizedRole, accountId);
        };
    }

    private Dtos.AccountViewDto getAccountBuggy(String userId, String tenantId, String role, UUID accountId) {
        Dtos.AccountViewDto result = cachedAccounts.getAccountUnsafe(userId, tenantId, role, accountId);
        if (!userId.equals(result.ownerUserId())) {
            metrics.authMismatch();
            log.warn(
                    "auth_mismatch_detected {} {} {} {}",
                    kv("event", "auth_mismatch_detected"),
                    kv("accountId", accountId),
                    kv("userId", userId),
                    kv("tenantId", tenantId),
                    kv("cacheName", AccountCacheService.ACCOUNT_VIEW)
            );
        }
        return result;
    }

    private Dtos.AccountViewDto getAccountSafe(String userId, String tenantId, String role, UUID accountId) {
        authorization.checkAccess(userId, tenantId, role, accountId);
        return cachedAccounts.getAccountData(accountId);
    }

    private Dtos.AccountViewDto getAccountWithContextKey(String userId, String tenantId, String role, UUID accountId) {
        return cachedAccounts.getAccountWithContextKey(userId, tenantId, role, accountId);
    }

    @Transactional
    void grant(UUID accountId, Dtos.PermissionRequest request) {
        permissions.save(new AccountPermission(
                accountId,
                request.userId(),
                request.tenantId(),
                normalizeRole(request.role())
        ));
        afterCommit(() -> cachedAccounts.evictAfterCommit(accountId));
    }

    @Transactional
    void revoke(UUID accountId, Dtos.PermissionRequest request) {
        permissions.deleteByAccountIdAndUserIdAndTenantIdAndRole(
                accountId,
                request.userId(),
                request.tenantId(),
                normalizeRole(request.role())
        );
        afterCommit(() -> cachedAccounts.evictAfterCommit(accountId));
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Role must not be blank");
        }
        return role.trim().toUpperCase(Locale.ROOT);
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}

class AccountNotFoundException extends RuntimeException {
}

class AccessDeniedForDemoException extends RuntimeException {
}
