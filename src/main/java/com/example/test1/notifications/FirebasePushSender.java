package com.example.test1.notifications;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class FirebasePushSender {
    private static final Logger log = LoggerFactory.getLogger(FirebasePushSender.class);
    @Value("${notifications.push.enabled:false}")
    private boolean enabled;
    private volatile boolean ready;

    @PostConstruct
    public void initialize() {
        if (!enabled) {
            log.info("FCM push is disabled; in-app notifications are still active");
            return;
        }
        try {
            synchronized (FirebaseApp.class) {
                if (FirebaseApp.getApps().isEmpty()) {
                    FirebaseApp.initializeApp(FirebaseOptions.builder()
                        .setCredentials(GoogleCredentials.getApplicationDefault())
                        .build());
                }
            }
            ready = true;
        } catch (IOException | IllegalStateException ex) {
            log.warn("Firebase Admin credentials unavailable; push disabled, inbox remains active: {}", ex.getMessage());
        }
    }

    public void send(String installationId, NotificationCreatedEvent event) {
        if (!ready) return;
        Message.Builder builder = Message.builder()
            .setFid(installationId)
            .setNotification(Notification.builder().setTitle(event.titleEn()).setBody(event.bodyEn()).build())
            .putData("notificationId", event.notificationId().toString())
            .putData("type", event.type());
        if (event.relatedOrderId() != null) builder.putData("orderId", event.relatedOrderId().toString());
        try {
            FirebaseMessaging.getInstance().send(builder.build());
        } catch (FirebaseMessagingException ex) {
            // Never fail checkout or status changes due to push delivery failures.
            log.warn("FCM send failed (code={})", ex.getMessagingErrorCode());
        } catch (IllegalStateException ex) {
            log.warn("FCM temporarily unavailable: {}", ex.getMessage());
        }
    }
}
