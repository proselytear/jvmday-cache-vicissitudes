package com.proselyte.cachelab;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

enum ProductStatus {
    ACTIVE,
    DISABLED
}

enum AccountStatus {
    ACTIVE,
    BLOCKED
}

enum RedisMode {
    NORMAL,
    FAIL_OPEN,
    FAIL_CLOSED
}

enum SecurityMode {
    BUGGY_ACCOUNT_ID_KEY,
    SAFE_AUTH_BEFORE_CACHE,
    SAFE_CONTEXT_KEY
}

@Entity
@Table(name = "products")
class Product {
    @Id
    UUID id;

    @Column(nullable = false, unique = true)
    String sku;

    @Column(nullable = false)
    String name;

    @Column(nullable = false)
    String description;

    @Column(nullable = false)
    BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    ProductStatus status;

    @Version
    long version;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    protected Product() {
    }

    Product(UUID id, String sku, String name, String description, BigDecimal price) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.price = price;
        this.status = ProductStatus.ACTIVE;
        this.version = 1;
        this.updatedAt = Instant.now();
    }

    void update(Dtos.UpdateProductRequest request) {
        if (request.name() != null) {
            this.name = request.name();
        }
        if (request.description() != null) {
            this.description = request.description();
        }
        if (request.price() != null) {
            this.price = request.price();
        }
        if (request.status() != null) {
            this.status = request.status();
        }
        this.version++;
        this.updatedAt = Instant.now();
    }

    @PrePersist
    @PreUpdate
    void touch() {
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }
}

@Entity
@Table(name = "product_prices")
class ProductPrice {
    @Id
    UUID id;

    @Column(name = "product_id", nullable = false)
    UUID productId;

    @Column(nullable = false)
    String currency;

    @Column(nullable = false)
    BigDecimal amount;

    @Version
    long version;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    protected ProductPrice() {
    }

    ProductPrice(UUID productId, BigDecimal amount) {
        this.id = UUID.randomUUID();
        this.productId = productId;
        this.currency = "USD";
        this.amount = amount;
        this.version = 1;
        this.updatedAt = Instant.now();
    }
}

@Entity
@Table(name = "product_inventory")
class ProductInventory {
    @Id
    UUID id;

    @Column(name = "product_id", nullable = false)
    UUID productId;

    @Column(name = "available_qty", nullable = false)
    int availableQty;

    @Column(name = "reserved_qty", nullable = false)
    int reservedQty;

    @Version
    long version;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    protected ProductInventory() {
    }

    ProductInventory(UUID productId) {
        this.id = UUID.randomUUID();
        this.productId = productId;
        this.availableQty = 1000;
        this.reservedQty = 0;
        this.version = 1;
        this.updatedAt = Instant.now();
    }
}

@Entity
@Table(name = "accounts")
class Account {
    @Id
    UUID id;

    @Column(name = "tenant_id", nullable = false)
    String tenantId;

    @Column(name = "owner_user_id", nullable = false)
    String ownerUserId;

    @Column(nullable = false)
    BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    AccountStatus status;

    @Version
    long version;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    protected Account() {
    }

    Account(UUID id, String tenantId, String ownerUserId, BigDecimal balance) {
        this.id = id;
        this.tenantId = tenantId;
        this.ownerUserId = ownerUserId;
        this.balance = balance;
        this.status = AccountStatus.ACTIVE;
        this.version = 1;
        this.updatedAt = Instant.now();
    }
}

@Entity
@Table(name = "account_permissions")
class AccountPermission {
    @Id
    UUID id;

    @Column(name = "account_id", nullable = false)
    UUID accountId;

    @Column(name = "user_id", nullable = false)
    String userId;

    @Column(name = "tenant_id", nullable = false)
    String tenantId;

    @Column(nullable = false)
    String role;

    @Column(name = "granted_at", nullable = false)
    Instant grantedAt;

    protected AccountPermission() {
    }

    AccountPermission(UUID accountId, String userId, String tenantId, String role) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.userId = userId;
        this.tenantId = tenantId;
        this.role = role;
        this.grantedAt = Instant.now();
    }
}

@Entity
@Table(name = "audit_events")
class AuditEvent {
    @Id
    UUID id;

    @Column(name = "event_type", nullable = false)
    String eventType;

    @Column(name = "aggregate_type", nullable = false)
    String aggregateType;

    @Column(name = "aggregate_id")
    UUID aggregateId;

    @Column(nullable = false, columnDefinition = "jsonb")
    String payload;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    protected AuditEvent() {
    }
}
