package com.dms.oms.kafka.producer;

import com.dms.oms.dto.request.OmsOrderRequest;
import com.dms.oms.enums.OrderStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
@Slf4j
public class OmsEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.oms-order-received}")
    private String omsOrderReceivedTopic;

    @Value("${app.kafka.topics.oms-order-cancelled}")
    private String omsOrderCancelledTopic;

    @Value("${app.kafka.topics.oms-order-updated}")
    private String omsOrderUpdatedTopic;

    @Value("${app.kafka.topics.oms-callback-send}")
    private String omsCallbackSendTopic;

    @Value("${app.kafka.topics.oms-callback-failed}")
    private String omsCallbackFailedTopic;

    // ── Order Received ────────────────────────────────────────────

    public void publishOrderReceived(OmsOrderRequest request, UUID dmsOrderId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("omsOrderId",   request.getOmsOrderId());
        payload.put("omsOrderRef",  request.getOmsOrderRef());
        payload.put("dmsOrderId",   dmsOrderId != null ? dmsOrderId.toString() : null);
        payload.put("storeCode",    request.getStoreCode());
        payload.put("invoice",      toMap(request.getInvoice()));
        payload.put("customer",     toMap(request.getCustomer()));
        payload.put("deliveryAddress", toMap(request.getDeliveryAddress()));
        payload.put("orderDetails", toMap(request.getOrderDetails()));
        payload.put("packageInfo",  toMap(request.getPackageInfo()));
        payload.put("items",        request.getItems());

        KafkaEvent event = KafkaEvent.of(
                "dms.oms.order.received",
                request.getStoreCode(),
                payload
        );

        send(omsOrderReceivedTopic, request.getStoreCode(), event);
        log.info("Published dms.oms.order.received for omsOrderId={}", request.getOmsOrderId());
    }

    // ── Order Cancelled ───────────────────────────────────────────

    public void publishOrderCancelled(
            String omsOrderId, UUID dmsOrderId,
            String storeCode, String reason, String notes) {

        Map<String, Object> payload = new HashMap<>();
        payload.put("omsOrderId",          omsOrderId);
        payload.put("dmsOrderId",          dmsOrderId != null ? dmsOrderId.toString() : null);
        payload.put("storeCode",           storeCode);
        payload.put("cancellationReason",  reason);
        payload.put("cancellationNotes",   notes);
        payload.put("cancelledBy",         "OMS");

        KafkaEvent event = KafkaEvent.of("dms.oms.order.cancelled", storeCode, payload);
        send(omsOrderCancelledTopic, storeCode, event);
        log.info("Published dms.oms.order.cancelled for omsOrderId={}", omsOrderId);
    }

    // ── Callback Send ─────────────────────────────────────────────

    public void publishCallbackSend(
            String omsOrderId, UUID dmsOrderId,
            OrderStatus status, String trackingCode,
            Map<String, Object> driverInfo, Map<String, Object> locationInfo,
            String estimatedDeliveryAt) {

        Map<String, Object> payload = new HashMap<>();
        payload.put("event",               "ORDER_STATUS_UPDATE");
        payload.put("omsOrderId",          omsOrderId);
        payload.put("dmsOrderId",          dmsOrderId != null ? dmsOrderId.toString() : null);
        payload.put("dmsTrackingCode",     trackingCode);
        payload.put("status",              status.name());
        payload.put("driver",              driverInfo);
        payload.put("location",            locationInfo);
        payload.put("estimatedDeliveryAt", estimatedDeliveryAt);
        payload.put("trackingUrl",         "https://track.dms.com/" + trackingCode);

        KafkaEvent event = KafkaEvent.of("dms.oms.callback.send", omsOrderId, payload);
        send(omsCallbackSendTopic, omsOrderId, event);
        log.info("Published dms.oms.callback.send for omsOrderId={}, status={}", omsOrderId, status);
    }

    // ── Callback Failed ───────────────────────────────────────────

    public void publishCallbackFailed(
            UUID callbackId, String omsOrderId,
            int attemptCount, int maxAttempts,
            String nextRetryAt, int httpStatusCode, String errorMessage) {

        Map<String, Object> payload = new HashMap<>();
        payload.put("callbackId",    callbackId.toString());
        payload.put("omsOrderId",    omsOrderId);
        payload.put("attemptCount",  attemptCount);
        payload.put("maxAttempts",   maxAttempts);
        payload.put("nextRetryAt",   nextRetryAt);
        payload.put("httpStatusCode",httpStatusCode);
        payload.put("errorMessage",  errorMessage);

        KafkaEvent event = KafkaEvent.of("dms.oms.callback.failed", omsOrderId, payload);
        send(omsCallbackFailedTopic, omsOrderId, event);
        log.warn("Published dms.oms.callback.failed for callbackId={}, attempt={}/{}",
                callbackId, attemptCount, maxAttempts);
    }

    // ── Internal Send Helper ──────────────────────────────────────

    private void send(String topic, String key, KafkaEvent event) {
        CompletableFuture<SendResult<String, Object>> future =
                kafkaTemplate.send(topic, key, event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish event {} to topic {}: {}",
                        event.getEventType(), topic, ex.getMessage());
            }
        });
    }

    // ── Util ──────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private Map<String, Object> toMap(Object obj) {
        if (obj == null) return Map.of();
        try {
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            mapper.findAndRegisterModules();
            return mapper.convertValue(obj, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }
}
