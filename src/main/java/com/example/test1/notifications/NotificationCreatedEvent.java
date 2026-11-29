package com.example.test1.notifications;

import java.util.UUID;

public record NotificationCreatedEvent(UUID recipientId, UUID notificationId,
    String titleEn, String bodyEn, String type, UUID relatedOrderId) { }
