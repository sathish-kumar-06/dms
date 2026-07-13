package com.dms.notification.service.channel;

import com.dms.notification.entity.NotificationLog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Push notification via FCM (Firebase Cloud Messaging).
 * Stub logs in dev; swap for real FCM HTTP v1 API call in production.
 */
@Component("PUSH")
@Slf4j
public class PushChannelProvider implements ChannelProvider {

    @Value("${app.notification.push.provider:stub}")
    private String provider;

    @Value("${app.notification.push.fcm-server-key:}")
    private String fcmKey;

    @Override
    public String send(NotificationLog notif) throws NotificationDeliveryException {
        if (notif.getRecipientFcmToken() == null || notif.getRecipientFcmToken().isBlank()) {
            throw new NotificationDeliveryException("No FCM token for recipient");
        }
        if ("fcm".equalsIgnoreCase(provider)) {
            return sendViaFcm(notif);
        }
        // Stub
        String msgId = "STUB-PUSH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.info("[STUB PUSH] token={}... title={}", notif.getRecipientFcmToken().substring(0, 8),
                notif.getSubject());
        return msgId;
    }

    private String sendViaFcm(NotificationLog notif) throws NotificationDeliveryException {
        // Real impl — POST https://fcm.googleapis.com/v1/projects/{project}/messages:send
        // Body: { message: { token: fcmToken, notification: { title, body } } }
        // Auth: Bearer <OAuth2 token from service account>
        log.info("[FCM PUSH] token={}...", notif.getRecipientFcmToken().substring(0, 8));
        return "FCM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
