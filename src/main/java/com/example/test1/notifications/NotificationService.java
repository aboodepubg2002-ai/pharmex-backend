package com.example.test1.notifications;

import com.example.test1.order.Order;
import com.example.test1.userAccount.UserAccount;
import com.example.test1.userAccount.UserAccountRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final NotificationDeviceRepository devices;
    private final UserAccountRepository users;
    private final ApplicationEventPublisher events;

    public NotificationService(NotificationRepository notifications,
            NotificationDeviceRepository devices, UserAccountRepository users,
            ApplicationEventPublisher events) {
        this.notifications = notifications;
        this.devices = devices;
        this.users = users;
        this.events = events;
    }

    private UserAccount currentUser(String email) {
        if (email == null || email.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required");
        return users.findByEmail(email).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
    }

    @Transactional(readOnly = true)
    public NotificationDTO.InboxResponse inbox(String email, int page, int size, boolean unreadOnly) {
        UUID userId = currentUser(email).getId();
        if (page < 0 || size < 1 || size > 50)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page/size");
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<AppNotification> result = unreadOnly
            ? notifications.findByRecipient_IdAndReadAtIsNull(userId, pageable)
            : notifications.findByRecipient_Id(userId, pageable);
        return new NotificationDTO.InboxResponse(result.getContent().stream().map(this::map).toList(),
            page, result.hasNext(), notifications.countByRecipient_IdAndReadAtIsNull(userId));
    }

    @Transactional(readOnly = true)
    public NotificationDTO.UnreadCountResponse unreadCount(String email) {
        return new NotificationDTO.UnreadCountResponse(
            notifications.countByRecipient_IdAndReadAtIsNull(currentUser(email).getId()));
    }

    @Transactional
    public NotificationDTO.UpdateReadResponse markRead(String email, UUID id) {
        var entity = notifications.findByIdAndRecipient_Id(id, currentUser(email).getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (entity.getReadAt() == null) entity.setReadAt(Instant.now());
        return new NotificationDTO.UpdateReadResponse(true);
    }

    @Transactional
    public NotificationDTO.UpdateReadResponse markAllRead(String email) {
        notifications.markAllRead(currentUser(email).getId(), Instant.now());
        return new NotificationDTO.UpdateReadResponse(true);
    }

    @Transactional
    public NotificationDTO.DeviceResponse registerDevice(String email, NotificationDTO.RegisterDeviceRequest data) {
        if (data == null || data.installationId() == null ||
            data.installationId().isBlank() || data.installationId().length() > 255)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid installation ID");
        String platform = data.platform() == null ? "ANDROID" : data.platform().trim().toUpperCase(Locale.ROOT);
        if (!platform.equals("ANDROID") && !platform.equals("IOS"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported platform");
        UserAccount owner = currentUser(email);
        // Unique FID: reassign it safely when another account logs into the same phone.
        // DB unique constraint resolves accidental concurrent duplicates.
        NotificationDevice entity = devices.findByInstallationId(data.installationId()).orElseGet(NotificationDevice::new);
        entity.setInstallationId(data.installationId());
        entity.setRecipient(owner);
        entity.setPlatform(platform);
        entity.setUpdatedAt(Instant.now());
        devices.saveAndFlush(entity);
        return new NotificationDTO.DeviceResponse(true);
    }

    @Transactional
    public NotificationDTO.DeviceResponse unregisterDevice(String email, NotificationDTO.RegisterDeviceRequest data) {
        if (data == null || data.installationId() == null || data.installationId().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Installation ID required");
        UUID ownerId = currentUser(email).getId();
        devices.findByInstallationId(data.installationId()).ifPresent(device -> {
            if (device.getRecipient().getId().equals(ownerId)) devices.delete(device);
        });
        return new NotificationDTO.DeviceResponse(true);
    }

    /** Called during checkout transaction. The persisted record survives even if FCM fails. */
    @Transactional
    public void orderCreated(Order order) {
        String pharmacyName = order.getPharmacy().getPharmacyName();
        create(order.getWarehouse().getUserAccount(), AppNotification.Type.ORDER_NEW,
            "طلب جديد من صيدلية", "New pharmacy order",
            "وصل طلب جديد من " + pharmacyName,
            "New order received from " + pharmacyName,
            order.getId());
    }

    /** Called during successful order-status transaction. */
    @Transactional
    public void orderStatusChanged(Order order) {
        String status = order.getStatus().name();
        create(order.getPharmacy().getUserAccount(), AppNotification.Type.ORDER_STATUS,
            "تحديث حالة الطلب", "Order status updated",
            "حالة طلبك الآن: " + status,
            "Your order status is now: " + status,
            order.getId());
    }

    @Transactional
    public void create(UserAccount recipient, AppNotification.Type type,
                       String titleAr, String titleEn, String bodyAr, String bodyEn, UUID orderId) {
        AppNotification record = new AppNotification();
        record.setRecipient(recipient);
        record.setType(type);
        record.setTitleAr(titleAr);
        record.setTitleEn(titleEn);
        record.setBodyAr(bodyAr);
        record.setBodyEn(bodyEn);
        record.setRelatedOrderId(orderId);
        notifications.save(record);
        events.publishEvent(new NotificationCreatedEvent(recipient.getId(), record.getId(),
            titleEn, bodyEn, type.name(), orderId));
    }

    private NotificationDTO.NotificationResponse map(AppNotification n) {
        return new NotificationDTO.NotificationResponse(n.getId(), n.getType().name(),
            n.getTitleAr(), n.getTitleEn(), n.getBodyAr(), n.getBodyEn(),
            n.getRelatedOrderId(), n.getCreatedAt(), n.getReadAt());
    }
}
