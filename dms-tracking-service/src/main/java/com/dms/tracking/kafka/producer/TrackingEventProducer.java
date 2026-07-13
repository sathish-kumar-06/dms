package com.dms.tracking.kafka.producer;

import com.dms.tracking.entity.OrderTrackingSnapshot;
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
public class TrackingEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.tracking-events}")
    private String trackingEventsTopic;

    public void publishEtaUpdated(OrderTrackingSnapshot snap) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId",          UUID.randomUUID().toString());
        event.put("eventType",        "dms.tracking.eta.updated");
        event.put("source",           "tracking-service");
        event.put("occurredAt",       LocalDateTime.now().toString());
        event.put("orderId",          snap.getOrderId().toString());
        event.put("trackingCode",     snap.getTrackingCode());
        event.put("driverId",         snap.getDriverId() != null ? snap.getDriverId().toString() : null);
        event.put("etaMinutes",       snap.getEtaMinutes());
        event.put("estimatedArrival", snap.getEstimatedArrival() != null ? snap.getEstimatedArrival().toString() : null);
        event.put("driverLat",        snap.getDriverLat());
        event.put("driverLon",        snap.getDriverLon());

        kafkaTemplate.send(trackingEventsTopic, snap.getOrderId().toString(), event)
                .whenComplete((r, ex) -> {
                    if (ex != null) log.error("Failed to publish tracking event: {}", ex.getMessage());
                });
    }
}
