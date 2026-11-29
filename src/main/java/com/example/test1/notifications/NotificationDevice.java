package com.example.test1.notifications;

import com.example.test1.userAccount.UserAccount;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;
import java.time.Instant;
import java.util.UUID;

/** FID belongs to one currently logged-in account, not to the device forever. */
@Entity
@Table(name = "notification_devices", uniqueConstraints =
        @UniqueConstraint(name = "uq_notification_installation_id", columnNames = "installation_id"),
        indexes = @Index(name = "idx_notification_devices_recipient", columnList = "recipient_id"))
@Getter @Setter @NoArgsConstructor
public class NotificationDevice {
    @Id @GeneratedValue @UuidGenerator
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private UserAccount recipient;

    @Column(name = "installation_id", nullable = false, length = 255)
    private String installationId;

    @Column(nullable = false, length = 20)
    private String platform;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
