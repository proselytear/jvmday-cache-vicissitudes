package com.proselyte.cachelab;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProductRepository extends JpaRepository<Product, UUID> {
    Optional<Product> findBySku(String sku);

    List<Product> findByStatusOrderBySkuAsc(ProductStatus status, Pageable pageable);
}

interface ProductPriceRepository extends JpaRepository<ProductPrice, UUID> {
    void deleteByProductId(UUID productId);
}

interface ProductInventoryRepository extends JpaRepository<ProductInventory, UUID> {
    void deleteByProductId(UUID productId);
}

interface AccountRepository extends JpaRepository<Account, UUID> {
}

interface AccountPermissionRepository extends JpaRepository<AccountPermission, UUID> {
    boolean existsByAccountIdAndUserIdAndTenantIdAndRole(
            UUID accountId,
            String userId,
            String tenantId,
            String role
    );

    void deleteByAccountIdAndUserIdAndTenantIdAndRole(
            UUID accountId,
            String userId,
            String tenantId,
            String role
    );
}
