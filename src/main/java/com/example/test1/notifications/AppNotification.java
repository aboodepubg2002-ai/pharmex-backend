package com.example.test1.notifications;

import com.example.test1.userAccount.UserAccount;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_notifications", indexes = {
        @Index(name = "idx_notifications_recipient_created", columnList = "recipient_id,created_at"),
        @Index(name = "idx_notifications_recipient_read", columnList = "recipient_id,read_at")
})
@Getter @Setter @NoArgsConstructor
public class AppNotification {
    public enum Type { ORDER_NEW, ORDER_STATUS, LOW_STOCK, IMPORT_COMPLETE }

    @Id @GeneratedValue @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private UserAccount recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Type type;

    @Column(name = "title_ar", nullable = false, length = 180)
    private String titleAr;
    @Column(name = "title_en", nullable = false, length = 180)
    private String titleEn;
    @Column(name = "body_ar", nullable = false, length = 1000)
    private String bodyAr;
    @Column(name = "body_en", nullable = false, length = 1000)
    private String bodyEn;

    @Column(name = "related_order_id")
    private UUID relatedOrderId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "read_at")
    private Instant readAt;
}
