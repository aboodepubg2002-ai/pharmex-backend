package com.example.test1.admin.pharmacies;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "admin_pharmacy_review", indexes = {
    @Index(name = "idx_apr_pharmacy_time", columnList = "pharmacy_id,created_at")
})
@Getter @NoArgsConstructor
public class AdminPharmacyReview {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;
    @Column(name = "pharmacy_id", nullable = false)
    private UUID pharmacyId;
    @Column(name = "admin_user_id", nullable = false)
    private UUID adminUserId;
    @Column(name = "admin_email", nullable = false, length = 250)
    private String adminEmail;
    @Column(name = "old_status", nullable = false, length = 32)
    private String oldStatus;
    @Column(name = "new_status", nullable = false, length = 32)
    private String newStatus;
    @Column(name = "reason", nullable = false, length = 500)
    private String reason;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public AdminPharmacyReview(UUID pharmacyId, UUID adminUserId, String adminEmail,
                               String oldStatus, String newStatus, String reason) {
        this.pharmacyId = pharmacyId;
        this.adminUserId = adminUserId;
        this.adminEmail = adminEmail;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.reason = reason;
        this.createdAt = Instant.now();
    }
}
