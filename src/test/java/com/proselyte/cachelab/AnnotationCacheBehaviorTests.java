package com.proselyte.cachelab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(AnnotationCacheBehaviorTests.Config.class)
class AnnotationCacheBehaviorTests {
    private static final UUID PRODUCT_ID = UUID.fromString("00000000-0000-0000-0000-000000000123");
    private static final UUID ACCOUNT_ID = UUID.fromString("11111111-1111-1111-1111-111111111123");

    @Autowired
    ProductCardCacheService productCards;

    @Autowired
    AccountService accounts;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    AccountPermissionRepository permissions;

    @Autowired
    DemoStateService state;

    @Autowired
    CacheManager cacheManager;

    @Autowired
    CacheFailureContext failureContext;

    @Autowired
    DbFallbackGuard dbFallbackGuard;

    @Autowired
    RedisFailureCircuit redisFailureCircuit;

    @BeforeEach
    void resetCachesAndMocks() {
        cacheManager.getCache(ProductCardCacheService.PRODUCT_CARD).clear();
        cacheManager.getCache(AccountCacheService.ACCOUNT_VIEW).clear();
        cacheManager.getCache(AccountCacheService.ACCOUNT_DATA).clear();
        when(dbFallbackGuard.execute(eq(ProductCardCacheService.PRODUCT_CARD), any()))
                .thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(1).get());
        when(redisFailureCircuit.isOpen()).thenReturn(false);
        when(state.redisMode()).thenReturn(RedisMode.NORMAL);
        when(state.controlledDbFallback()).thenReturn(false);
        when(state.securityMode()).thenReturn(SecurityMode.SAFE_AUTH_BEFORE_CACHE);
        clearInvocations(productRepository, permissions, dbFallbackGuard);
    }

    @Test
    void cacheableProductHitSkipsRepositoryLoader() {
        Dtos.ProductCardCacheDto first = productCards.getProductCard(PRODUCT_ID);
        Dtos.ProductCardCacheDto second = productCards.getProductCard(PRODUCT_ID);

        assertThat(second).isEqualTo(first);
        verify(productRepository, times(1)).findById(PRODUCT_ID);
    }

    @Test
    void productCardGetFailureUsesControlledDbFallback() {
        failureContext.markGetFailure(ProductCardCacheService.PRODUCT_CARD);

        Dtos.ProductCardCacheDto result = productCards.getProductCard(PRODUCT_ID);

        assertThat(result.id()).isEqualTo(PRODUCT_ID);
        verify(dbFallbackGuard, times(1))
                .execute(eq(ProductCardCacheService.PRODUCT_CARD), any());
        verify(productRepository, times(1)).findById(PRODUCT_ID);
    }

    @Test
    void openRedisCircuitBypassesCacheAndKeepsDbBudget() {
        when(redisFailureCircuit.isOpen()).thenReturn(true);

        Dtos.ProductCardCacheDto result = productCards.getProductCard(PRODUCT_ID);

        assertThat(result.id()).isEqualTo(PRODUCT_ID);
        verify(dbFallbackGuard, times(1))
                .execute(eq(ProductCardCacheService.PRODUCT_CARD), any());
    }

    @Test
    void openRedisCircuitFailsClosedWithoutCallingRepository() {
        when(redisFailureCircuit.isOpen()).thenReturn(true);
        when(state.redisMode()).thenReturn(RedisMode.FAIL_CLOSED);

        assertThatThrownBy(() -> productCards.getProductCard(PRODUCT_ID))
                .isInstanceOf(RedisUnavailableException.class);
        verify(productRepository, times(0)).findById(PRODUCT_ID);
    }

    @Test
    void unsafeAccountHitSkipsAuthButSafeBoundaryDoesNot() {
        when(state.securityMode()).thenReturn(SecurityMode.BUGGY_ACCOUNT_ID_KEY);
        Dtos.AccountViewDto authorized = accounts.getAccount("user-a", "tenant-1", "MANAGER", ACCOUNT_ID);
        Dtos.AccountViewDto leaked = accounts.getAccount("user-b", "tenant-1", "MANAGER", ACCOUNT_ID);

        assertThat(leaked).isEqualTo(authorized);
        verify(permissions, times(1))
                .existsByAccountIdAndUserIdAndTenantIdAndRole(
                        ACCOUNT_ID,
                        "user-a",
                        "tenant-1",
                        "MANAGER"
                );
        verify(permissions, times(0))
                .existsByAccountIdAndUserIdAndTenantIdAndRole(
                        ACCOUNT_ID,
                        "user-b",
                        "tenant-1",
                        "MANAGER"
                );

        cacheManager.getCache(AccountCacheService.ACCOUNT_DATA).clear();
        when(state.securityMode()).thenReturn(SecurityMode.SAFE_AUTH_BEFORE_CACHE);

        assertThatThrownBy(() -> accounts.getAccount("user-b", "tenant-1", "MANAGER", ACCOUNT_ID))
                .isInstanceOf(AccessDeniedForDemoException.class);
        verify(permissions, times(1))
                .existsByAccountIdAndUserIdAndTenantIdAndRole(
                        ACCOUNT_ID,
                        "user-b",
                        "tenant-1",
                        "MANAGER"
                );
    }

    @Configuration(proxyBeanMethods = false)
    @EnableCaching
    static class Config {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager(
                    ProductCardCacheService.PRODUCT_CARD,
                    AccountCacheService.ACCOUNT_VIEW,
                    AccountCacheService.ACCOUNT_DATA
            );
        }

        @Bean
        ProductRepository productRepository() {
            ProductRepository repository = mock(ProductRepository.class);
            Product product = new Product(
                    PRODUCT_ID,
                    "sku-0123",
                    "Product 123",
                    "A cached product",
                    new BigDecimal("12.30")
            );
            when(repository.findById(any())).thenReturn(Optional.of(product));
            return repository;
        }

        @Bean
        AccountRepository accountRepository() {
            AccountRepository repository = mock(AccountRepository.class);
            Account account = new Account(
                    ACCOUNT_ID,
                    "tenant-1",
                    "user-a",
                    new BigDecimal("100.00")
            );
            when(repository.findById(any())).thenReturn(Optional.of(account));
            return repository;
        }

        @Bean
        AccountPermissionRepository accountPermissionRepository() {
            AccountPermissionRepository repository = mock(AccountPermissionRepository.class);
            when(repository.existsByAccountIdAndUserIdAndTenantIdAndRole(
                    ACCOUNT_ID,
                    "user-a",
                    "tenant-1",
                    "MANAGER"
            )).thenReturn(true);
            return repository;
        }

        @Bean
        DemoStateService demoStateService() {
            DemoStateService state = mock(DemoStateService.class);
            when(state.productCardDbDelayMs()).thenReturn(0L);
            when(state.accountDbDelayMs()).thenReturn(0L);
            when(state.securityMode()).thenReturn(SecurityMode.SAFE_AUTH_BEFORE_CACHE);
            return state;
        }

        @Bean
        DatabaseDelayService databaseDelayService() {
            return mock(DatabaseDelayService.class);
        }

        @Bean
        DemoMetrics demoMetrics() {
            return new DemoMetrics(new SimpleMeterRegistry(), properties());
        }

        @Bean
        ProductCardCacheService productCardCacheService(
                ProductRepository products,
                DemoStateService state,
                DemoMetrics metrics,
                DatabaseDelayService delays,
                CacheFailureContext failureContext,
                DbFallbackGuard dbFallbackGuard
        ) {
            return new ProductCardCacheService(
                    products,
                    state,
                    metrics,
                    delays,
                    failureContext,
                    dbFallbackGuard
            );
        }

        @Bean
        CacheFailureContext cacheFailureContext() {
            return new CacheFailureContext();
        }

        @Bean
        RedisFailureCircuit redisFailureCircuit() {
            RedisFailureCircuit circuit = mock(RedisFailureCircuit.class);
            when(circuit.isOpen()).thenReturn(false);
            return circuit;
        }

        @Bean("redisCircuitCacheResolver")
        RedisCircuitCacheResolver redisCircuitCacheResolver(
                CacheManager cacheManager,
                RedisFailureCircuit circuit,
                CacheFailureContext failureContext,
                DemoStateService state
        ) {
            return new RedisCircuitCacheResolver(
                    cacheManager,
                    circuit,
                    failureContext,
                    state
            );
        }

        @Bean
        DbFallbackGuard dbFallbackGuard() {
            return mock(DbFallbackGuard.class);
        }

        @Bean
        AccountAuthorizationService accountAuthorizationService(AccountPermissionRepository permissions) {
            return new AccountAuthorizationService(permissions);
        }

        @Bean
        AccountCacheService accountCacheService(
                AccountRepository accounts,
                AccountAuthorizationService authorization,
                DatabaseDelayService delays,
                DemoStateService state
        ) {
            return new AccountCacheService(accounts, authorization, delays, state);
        }

        @Bean
        AccountService accountService(
                AccountPermissionRepository permissions,
                AccountAuthorizationService authorization,
                AccountCacheService cachedAccounts,
                DemoStateService state,
                DemoMetrics metrics
        ) {
            return new AccountService(permissions, authorization, cachedAccounts, state, metrics);
        }

        private static CacheLabProperties properties() {
            return new CacheLabProperties(
                    "annotation-test",
                    new CacheLabProperties.Demo("final-reference", 0, 0, 0, false),
                    new CacheLabProperties.Cache(
                            "v3",
                            Duration.ofMinutes(10),
                            Duration.ofSeconds(30),
                            Duration.ofSeconds(15),
                            Duration.ofSeconds(60),
                            0
                    ),
                    new CacheLabProperties.Fallback(4, 20)
            );
        }
    }
}
