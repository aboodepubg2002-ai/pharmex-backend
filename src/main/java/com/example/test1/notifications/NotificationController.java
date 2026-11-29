package com.example.test1.notifications;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) { this.service = service; }

    @GetMapping
    public NotificationDTO.InboxResponse inbox(Authentication auth,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return service.inbox(auth.getName(), page, size, unreadOnly);
    }

    @GetMapping("/unread-count")
    public NotificationDTO.UnreadCountResponse unreadCount(Authentication auth) {
        return service.unreadCount(auth.getName());
    }

    @PatchMapping("/{id}/read")
    public NotificationDTO.UpdateReadResponse markRead(Authentication auth, @PathVariable UUID id) {
        return service.markRead(auth.getName(), id);
    }

    @PatchMapping("/read-all")
    public NotificationDTO.UpdateReadResponse markAll(Authentication auth) {
        return service.markAllRead(auth.getName());
    }

    @PostMapping("/devices")
    public NotificationDTO.DeviceResponse register(Authentication auth,
            @RequestBody NotificationDTO.RegisterDeviceRequest body) {
        return service.registerDevice(auth.getName(), body);
    }

    @PostMapping("/devices/unregister")
    public NotificationDTO.DeviceResponse unregister(Authentication auth,
            @RequestBody NotificationDTO.RegisterDeviceRequest body) {
        return service.unregisterDevice(auth.getName(), body);
    }
}
