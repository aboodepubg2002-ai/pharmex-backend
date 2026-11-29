package com.example.test1.warehousProduct;

import java.math.BigDecimal;
import java.util.UUID;
import java.time.Instant;

import org.hibernate.annotations.UuidGenerator;

import com.example.test1.product.Product;
import com.example.test1.warehouse.Warehouse;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity (name = "warehouse_product")
@AllArgsConstructor 
@NoArgsConstructor 
@Setter 
@Getter 
@Builder 
public class WarehouseProduct {
    @Id 
    @GeneratedValue (generator = "UUID")
    @UuidGenerator 
    private UUID id;

    @Column (nullable = false)
    private BigDecimal price;

    @Column (nullable = false)
    private int quantity;

    @ManyToOne (fetch = FetchType.LAZY , optional = false)
    @JoinColumn (name = "wareHouse_id" , nullable = false)
    private Warehouse wareHouse;

    @ManyToOne (fetch = FetchType.LAZY , optional = false)
    @JoinColumn (name = "product_id" , nullable = false)
    private Product product;

    // True only for products CREATED by this warehouse's own marketplace API.
    @Builder.Default
    @Column(name="seller_managed", nullable=false)
    private boolean sellerManaged = false;

    // Stable external SKU for safe idempotent Excel re-imports (unique per warehouse).
    @Column(name="seller_sku", length=90)
    private String sellerSku;

    // Admin blocking is distinct from the warehouse's own archive control.
    @Builder.Default
    @Column(name="admin_blocked", nullable=false)
    private boolean adminBlocked = false;

    @Column(name="admin_block_reason", length=500)
    private String adminBlockReason;

    @Column(name="admin_blocked_by", length=250)
    private String adminBlockedBy;

    @Column(name="admin_blocked_at")
    private Instant adminBlockedAt;

    // Soft archive: keep historical OrderItem references intact.
    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;
}
