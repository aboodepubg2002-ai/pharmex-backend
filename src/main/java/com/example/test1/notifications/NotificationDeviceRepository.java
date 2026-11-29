package com.example.test1.notifications;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationDeviceRepository extends JpaRepository<NotificationDevice, UUID> {
    Optional<NotificationDevice> findByInstallationId(String installationId);
    List<NotificationDevice> findByRecipient_Id(UUID recipientId);
}
