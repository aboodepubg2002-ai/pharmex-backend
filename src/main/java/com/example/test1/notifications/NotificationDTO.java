package com.example.test1.notifications;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NotificationDTO {
    private NotificationDTO() { }

    public record RegisterDeviceRequest(String installationId, String platform) { }
    public record DeviceResponse(boolean success) { }
    public record NotificationResponse(UUID id, String type, String titleAr,
        String titleEn, String bodyAr, String bodyEn, UUID relatedOrderId,
        Instant createdAt, Instant readAt) { }
    public record InboxResponse(List<NotificationResponse> items, int page,
        boolean hasMore, long unreadCount) { }
    public record UnreadCountResponse(long count) { }
    public record UpdateReadResponse(boolean success) { }
}
