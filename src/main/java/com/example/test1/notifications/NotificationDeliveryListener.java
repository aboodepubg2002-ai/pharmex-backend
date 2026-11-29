package com.example.test1.notifications;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationDeliveryListener {
    private final NotificationDeviceRepository devices;
    private final FirebasePushSender sender;

    public NotificationDeliveryListener(NotificationDeviceRepository devices, FirebasePushSender sender) {
        this.devices = devices;
        this.sender = sender;
    }

    @Async("notificationPushExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(NotificationCreatedEvent event) {
        for (NotificationDevice device : devices.findByRecipient_Id(event.recipientId())) {
            sender.send(device.getInstallationId(), event);
        }
    }
}
