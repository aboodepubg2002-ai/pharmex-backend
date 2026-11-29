package com.example.test1.admin.marketplace;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

/** Historical audit event; block/unblock does not delete a listing or an order. */
@Entity
@Table(name="dawakom_marketplace_moderation")
@Getter @Setter
public class MarketplaceModerationEvent {
    @Id @GeneratedValue @UuidGenerator private UUID id;
    @Column(name="listing_id",nullable=false) private UUID listingId;
    @Column(name="admin_email",nullable=false,length=250) private String adminEmail;
    @Column(name="action_type",nullable=false,length=20) private String actionType;
    @Column(name="reason",nullable=false,length=500) private String reason;
    @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt=Instant.now();
}
