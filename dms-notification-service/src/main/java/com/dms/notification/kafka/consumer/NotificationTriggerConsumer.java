package com.dms.notification.kafka.consumer;

import com.dms.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes dms.notification.trigger — a generic topic any service can publish to
 * when it needs a notification but doesn't want to know channel/template details.
 *
 * Expected payload fields:
 *   notificationType: ORDER_STATUS_CHANGED | DRIVER_OFFER | ETA_UPDATED | ...
 *   payload:          nested map with the event-specific data
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationTriggerConsumer {

    private final NotificationService notificationService;

    @KafkaListener(
            topics  = "${app.kafka.topics.notification-trigger}",
            groupId = "dms-notification-service-group"
    )
    public void onNotificationTrigger(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        try {
            String type = (String) event.get("notificationType");
            if (type == null) return;

            @SuppressWarnings("unchecked")
            Map<String, Object> payload = event.containsKey("payload")
                    ? (Map<String, Object>) event.get("payload")
                    : event;

            switch (type) {
                case "ORDER_STATUS_CHANGED" -> notificationService.notifyOrderStatusChanged(payload);
                case "DRIVER_OFFER"         -> notificationService.notifyDriverOffer(payload);
                default -> log.debug("Unhandled notification type at offset {}: {}", offset, type);
            }
        } catch (Exception e) {
            log.error("Failed to process notification trigger at offset {}: {}", offset, e.getMessage(), e);
        }
    }
}
