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
 * Consumes dms.dispatch.offer.sent → pushes notification to driver app.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DispatchOfferConsumer {

    private final NotificationService notificationService;

    @KafkaListener(
            topics  = "${app.kafka.topics.dispatch-offer-sent}",
            groupId = "dms-notification-service-group"
    )
    public void onDispatchOfferSent(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        try {
            notificationService.notifyDriverOffer(event);
        } catch (Exception e) {
            log.error("Failed to process dispatch offer event at offset {}: {}", offset, e.getMessage(), e);
        }
    }
}
