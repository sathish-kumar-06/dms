package com.dms.order.kafka.consumer;

import com.dms.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class OmsOrderConsumer {

    private final OrderService orderService;

    /**
     * Consumes dms.oms.order.received — published by OMS Bridge when OMS pushes a new order.
     * Converts the raw OMS payload into a DeliveryOrder.
     */
    @KafkaListener(
            topics   = "${app.kafka.topics.oms-order-received}",
            groupId  = "dms-order-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onOrderReceived(
            @Payload Map<String, Object> message,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        log.debug("Consumed order.received from offset={}", offset);
        try {
            Map<String, Object> payload = extractPayload(message);
            orderService.createOrderFromOmsEvent(payload);
        } catch (Exception e) {
            log.error("Failed to process oms.order.received event: {}", e.getMessage(), e);
            // Don't rethrow — prevents consumer group rebalance on bad messages
        }
    }

    /**
     * Consumes dms.oms.order.cancelled — cancels in-flight orders.
     */
    @KafkaListener(
            topics   = "${app.kafka.topics.oms-order-cancelled}",
            groupId  = "dms-order-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onOrderCancelled(
            @Payload Map<String, Object> message,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        log.debug("Consumed order.cancelled from offset={}", offset);
        try {
            Map<String, Object> payload = extractPayload(message);
            String omsOrderId = (String) payload.get("omsOrderId");
            String reason     = (String) payload.getOrDefault("cancellationReason", "Cancelled by OMS");
            if (omsOrderId != null) {
                orderService.cancelByOmsOrderId(omsOrderId, reason);
            }
        } catch (Exception e) {
            log.error("Failed to process oms.order.cancelled: {}", e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractPayload(Map<String, Object> message) {
        Object p = message.get("payload");
        return (p instanceof Map<?, ?> m) ? (Map<String, Object>) m : message;
    }
}
