package com.dms.order.kafka.producer;

import com.dms.order.entity.DeliveryOrder;
import com.dms.order.enums.OrderStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.order-status-changed}")
    private String statusChangedTopic;

    @Value("${app.kafka.topics.oms-callback-send}")
    private String omsCallbackTopic;

    @Value("${app.kafka.topics.dispatch-requested}")
    private String dispatchRequestedTopic;

    @Value("${app.kafka.topics.notification-trigger}")
    private String notificationTopic;

    // ── Status changed → all listeners ───────────────────

    public void publishStatusChanged(DeliveryOrder order, OrderStatus previousStatus, String actorRole) {
        Map<String, Object> event = buildEvent("dms.order.status.changed", order);
        event.put("previousStatus", previousStatus != null ? previousStatus.name() : null);
        event.put("actorRole", actorRole);

        send(statusChangedTopic, order.getStoreCode(), event);
        log.info("Published status change: {} → {} for order {}", previousStatus, order.getStatus(), order.getTrackingCode());
    }

    // ── OMS callback → OMS Bridge picks this up ───────────

    public void publishOmsCallback(DeliveryOrder order, Map<String, Object> driverInfo) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("event",               "ORDER_STATUS_UPDATE");
        payload.put("omsOrderId",          order.getOmsOrderId());
        payload.put("dmsOrderId",          order.getId().toString());
        payload.put("dmsTrackingCode",     order.getTrackingCode());
        payload.put("status",              order.getStatus().name());
        payload.put("estimatedDeliveryAt", order.getEstimatedDeliveryAt() != null
                ? order.getEstimatedDeliveryAt().toString() : null);
        payload.put("driver",              driverInfo);
        payload.put("trackingUrl",         order.getTrackingUrl());

        Map<String, Object> event = wrap("dms.oms.callback.send", order.getOmsOrderId(), payload);
        send(omsCallbackTopic, order.getOmsOrderId(), event);
        log.debug("OMS callback published for omsOrderId={}", order.getOmsOrderId());
    }

    // ── Dispatch request → Driver Service ────────────────

    public void publishDispatchRequested(DeliveryOrder order) {
        Map<String, Object> event = buildEvent("dms.dispatch.requested", order);
        event.put("dispatchMethod", order.getDispatchMethod().name());
        event.put("priority",       order.getPriority().name());
        event.put("orderType",      order.getOrderType().name());
        event.put("deliveryLat",    order.getDeliveryLatitude());
        event.put("deliveryLon",    order.getDeliveryLongitude());
        event.put("storeLat",       null);   // Driver Service resolves via store-service
        event.put("storeLon",       null);
        event.put("isFragile",      order.getIsFragile());
        event.put("requiresRefrigeration", order.getRequiresRefrigeration());
        event.put("packageWeightKg", order.getPackageWeightKg());

        send(dispatchRequestedTopic, order.getStoreCode(), event);
        log.info("Dispatch requested for order {}", order.getTrackingCode());
    }

    // ── Notification trigger → Notification Service ───────

    public void publishNotification(DeliveryOrder order, String notificationType) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("notificationType", notificationType);
        payload.put("orderId",          order.getId().toString());
        payload.put("trackingCode",     order.getTrackingCode());
        payload.put("customerName",     order.getCustomerName());
        payload.put("customerPhone",    order.getCustomerPhone());
        payload.put("customerEmail",    order.getCustomerEmail());
        payload.put("status",           order.getStatus().name());
        payload.put("storeCode",        order.getStoreCode());
        payload.put("trackingUrl",      order.getTrackingUrl());
        payload.put("estimatedDeliveryAt", order.getEstimatedDeliveryAt() != null
                ? order.getEstimatedDeliveryAt().toString() : null);

        Map<String, Object> event = wrap("dms.notification.trigger", order.getTrackingCode(), payload);
        send(notificationTopic, order.getTrackingCode(), event);
    }

    // ── Internal helpers ──────────────────────────────────

    private Map<String, Object> buildEvent(String eventType, DeliveryOrder order) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId",       UUID.randomUUID().toString());
        event.put("eventType",     eventType);
        event.put("source",        "order-service");
        event.put("occurredAt",    LocalDateTime.now().toString());
        event.put("orderId",       order.getId().toString());
        event.put("omsOrderId",    order.getOmsOrderId());
        event.put("trackingCode",  order.getTrackingCode());
        event.put("storeId",       order.getStoreId().toString());
        event.put("storeCode",     order.getStoreCode());
        event.put("status",        order.getStatus().name());
        event.put("driverId",      order.getDriverId() != null ? order.getDriverId().toString() : null);
        event.put("orderType",     order.getOrderType().name());
        event.put("priority",      order.getPriority().name());
        return event;
    }

    private Map<String, Object> wrap(String eventType, String partitionKey, Map<String, Object> payload) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId",      UUID.randomUUID().toString());
        event.put("eventType",    eventType);
        event.put("source",       "order-service");
        event.put("occurredAt",   LocalDateTime.now().toString());
        event.put("partitionKey", partitionKey);
        event.put("payload",      payload);
        return event;
    }

    private void send(String topic, String key, Map<String, Object> event) {
        kafkaTemplate.send(topic, key, event).whenComplete((r, ex) -> {
            if (ex != null) log.error("Failed to publish to {}: {}", topic, ex.getMessage());
        });
    }
}
