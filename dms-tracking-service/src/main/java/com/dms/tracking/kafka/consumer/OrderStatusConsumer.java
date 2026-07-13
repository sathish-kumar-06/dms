package com.dms.tracking.kafka.consumer;

import com.dms.tracking.service.TrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes order status changes — builds and updates tracking snapshots.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrderStatusConsumer {

    private final TrackingService trackingService;

    @KafkaListener(
            topics = "${app.kafka.topics.order-status-changed}",
            groupId = "dms-tracking-service-group"
    )
    public void onOrderStatusChanged(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        try {
            trackingService.onOrderStatusChanged(event);
        } catch (Exception e) {
            log.error("Failed to process order status event at offset {}: {}", offset, e.getMessage(), e);
        }
    }
}
