package com.example.test1.order;

import com.example.test1.pharmacy.Pharmacy;
import com.example.test1.warehouse.Warehouse;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One order belongs to exactly one pharmacy and one warehouse. */
@Entity
@Table(name = "pharmacy_orders", indexes = {
        @Index(name = "idx_po_pharmacy_created", columnList = "pharmacy_id,created_at"),
        @Index(name = "idx_po_warehouse_status", columnList = "warehouse_id,status")
})
@Getter @Setter @NoArgsConstructor
public class Order {
    public enum Status { PENDING, ACCEPTED, REJECTED, PREPARING, SHIPPED, DELIVERED, CANCELLED }

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pharmacy_id", nullable = false)
    private Pharmacy pharmacy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status = Status.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
        totalAmount = totalAmount.add(item.getLineTotal());
    }
}
