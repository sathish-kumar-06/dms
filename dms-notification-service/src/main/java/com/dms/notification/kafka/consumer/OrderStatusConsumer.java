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
 * Consumes dms.order.status.changed → notifies customer of delivery milestones.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrderStatusConsumer {

    private final NotificationService notificationService;

    @KafkaListener(
            topics   = "${app.kafka.topics.order-status-changed}",
            groupId  = "dms-notification-service-group"
    )
    public void onOrderStatusChanged(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        try {
            notificationService.notifyOrderStatusChanged(event);
        } catch (Exception e) {
            log.error("Failed to process order status event at offset {}: {}", offset, e.getMessage(), e);
        }
    }
}
