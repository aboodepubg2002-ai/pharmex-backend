package com.example.test1.admin.warehouseapproval;

import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "warehouse_approval_audit", indexes = {
        @Index(name = "idx_warehouse_review_id_time", columnList = "warehouse_id,created_at")
})
public class WarehouseApprovalAudit {
    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(name = "admin_id", nullable = false)
    private UUID adminId;

    @Column(name = "admin_email", nullable = false, length = 250)
    private String adminEmail;

    @Column(name = "old_status", nullable = false, length = 32)
    private String oldStatus;

    @Column(name = "new_status", nullable = false, length = 32)
    private String newStatus;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected WarehouseApprovalAudit() {}

    public WarehouseApprovalAudit(UUID warehouseId, UUID adminId, String adminEmail,
                                  String oldStatus, String newStatus, String reason) {
        this.warehouseId = warehouseId;
        this.adminId = adminId;
        this.adminEmail = adminEmail;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.reason = reason;
        this.createdAt = Instant.now();
    }
}
