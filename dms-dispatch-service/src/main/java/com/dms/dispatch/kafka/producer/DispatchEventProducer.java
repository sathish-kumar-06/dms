package com.dms.dispatch.kafka.producer;

import com.dms.dispatch.entity.*;
import com.dms.dispatch.service.DriverCandidate;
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
public class DispatchEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.dispatch-assigned}")
    private String dispatchAssignedTopic;

    @Value("${app.kafka.topics.dispatch-offer-sent}")
    private String offerSentTopic;

    @Value("${app.kafka.topics.notification-trigger}")
    private String notificationTopic;

    /**
     * Tell Order Service + Driver Service a driver has been assigned.
     * Order Service will call PATCH /orders/{id}/assign-driver.
     */
    public void publishDriverAssigned(DispatchAttempt attempt, DispatchOffer offer) {
        Map<String, Object> event = baseEvent("dms.dispatch.assigned", attempt);
        event.put("driverId",       offer.getDriverId().toString());
        event.put("driverCode",     offer.getDriverCode());
        event.put("vendorId",       offer.getVendorId() != null ? offer.getVendorId().toString() : null);
        event.put("distanceKm",     offer.getDistanceKm());
        event.put("etaMinutes",     offer.getEtaMinutes());
        event.put("assignedAt",     LocalDateTime.now().toString());

        send(dispatchAssignedTopic, attempt.getOrderId().toString(), event);
        log.info("publishDriverAssigned: order={} driver={}", attempt.getTrackingCode(), offer.getDriverCode());
    }

    /**
     * Push offer to driver app (via Notification Service).
     */
    public void publishOfferSent(DispatchAttempt attempt, DispatchOffer offer, DriverCandidate driver) {
        Map<String, Object> event = baseEvent("dms.dispatch.offer.sent", attempt);
        event.put("offerId",        offer.getId().toString());
        event.put("driverId",       driver.getDriverId().toString());
        event.put("driverCode",     driver.getDriverCode());
        event.put("distanceKm",     driver.getDistanceKm());
        event.put("etaMinutes",     driver.getEtaMinutes());
        event.put("expiresAt",      offer.getExpiresAt().toString());

        send(offerSentTopic, driver.getDriverId().toString(), event);

        // Also trigger a push notification to the driver app
        Map<String, Object> notif = new HashMap<>();
        notif.put("notificationType", "DRIVER_OFFER");
        notif.put("driverId",         driver.getDriverId().toString());
        notif.put("orderId",          attempt.getOrderId().toString());
        notif.put("trackingCode",     attempt.getTrackingCode());
        notif.put("city",             attempt.getCity());
        notif.put("expiresAt",        offer.getExpiresAt().toString());
        Map<String, Object> notifEvent = new HashMap<>();
        notifEvent.put("eventType", "dms.notification.trigger");
        notifEvent.put("payload",   notif);
        send(notificationTopic, driver.getDriverId().toString(), notifEvent);
    }

    public void publishNeedsManualDispatch(DispatchAttempt attempt) {
        Map<String, Object> event = baseEvent("dms.dispatch.manual.required", attempt);
        send(dispatchAssignedTopic, attempt.getOrderId().toString(), event);
        log.warn("Manual dispatch required for order {}", attempt.getTrackingCode());
    }

    public void publishEscalated(DispatchAttempt attempt, String reason) {
        Map<String, Object> event = baseEvent("dms.dispatch.escalated", attempt);
        event.put("reason", reason);
        send(dispatchAssignedTopic, attempt.getOrderId().toString(), event);
    }

    private Map<String, Object> baseEvent(String type, DispatchAttempt attempt) {
        Map<String, Object> e = new HashMap<>();
        e.put("eventId",      UUID.randomUUID().toString());
        e.put("eventType",    type);
        e.put("source",       "dispatch-service");
        e.put("occurredAt",   LocalDateTime.now().toString());
        e.put("attemptId",    attempt.getId().toString());
        e.put("orderId",      attempt.getOrderId().toString());
        e.put("trackingCode", attempt.getTrackingCode());
        e.put("storeCode",    attempt.getStoreCode());
        e.put("city",         attempt.getCity());
        e.put("priority",     attempt.getPriority());
        return e;
    }

    private void send(String topic, String key, Map<String, Object> event) {
        kafkaTemplate.send(topic, key, event).whenComplete((r, ex) -> {
            if (ex != null) log.error("Failed to publish to {}: {}", topic, ex.getMessage());
        });
    }
}
