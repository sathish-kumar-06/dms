package com.dms.driver.kafka.producer;

import com.dms.driver.dto.request.UpdateLocationRequest;
import com.dms.driver.entity.Driver;
import com.dms.driver.enums.AvailabilityStatus;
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
public class DriverEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.driver-events}")
    private String driverEventsTopic;

    @Value("${app.kafka.topics.driver-location}")
    private String driverLocationTopic;

    public void publishDriverCreated(Driver driver) {
        publish("dms.driver.created", driver);
    }

    public void publishDriverStatusChanged(Driver driver) {
        publish("dms.driver.status.changed", driver);
    }

    public void publishAvailabilityChanged(Driver driver, AvailabilityStatus previous) {
        Map<String, Object> event = buildBaseEvent("dms.driver.availability.changed", driver);
        event.put("previousAvailability", previous.name());
        send(driverEventsTopic, driver.getDriverCode(), event);
    }

    public void publishLocationUpdate(Driver driver, UpdateLocationRequest req) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId",      UUID.randomUUID().toString());
        event.put("eventType",    "dms.driver.location.updated");
        event.put("source",       "driver-service");
        event.put("occurredAt",   LocalDateTime.now().toString());
        event.put("driverId",     driver.getId().toString());
        event.put("driverCode",   driver.getDriverCode());
        event.put("latitude",     req.getLatitude());
        event.put("longitude",    req.getLongitude());
        event.put("speedKmh",     req.getSpeedKmh());
        event.put("heading",      req.getHeading());
        event.put("orderId",      req.getOrderId() != null ? req.getOrderId().toString() : null);
        event.put("timestamp",    LocalDateTime.now().toString());

        // Use driverId as key so all location events for a driver land on the same partition
        send(driverLocationTopic, driver.getId().toString(), event);
    }

    private void publish(String eventType, Driver driver) {
        Map<String, Object> event = buildBaseEvent(eventType, driver);
        send(driverEventsTopic, driver.getDriverCode(), event);
    }

    private Map<String, Object> buildBaseEvent(String eventType, Driver driver) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId",             UUID.randomUUID().toString());
        event.put("eventType",           eventType);
        event.put("source",              "driver-service");
        event.put("occurredAt",          LocalDateTime.now().toString());
        event.put("driverId",            driver.getId().toString());
        event.put("driverCode",          driver.getDriverCode());
        event.put("driverType",          driver.getDriverType().name());
        event.put("availabilityStatus",  driver.getAvailabilityStatus().name());
        event.put("driverStatus",        driver.getDriverStatus().name());
        event.put("city",                driver.getCity());
        event.put("vendorId",            driver.getVendor() != null ? driver.getVendor().getId().toString() : null);
        return event;
    }

    private void send(String topic, String key, Map<String, Object> event) {
        kafkaTemplate.send(topic, key, event).whenComplete((r, ex) -> {
            if (ex != null) log.error("Failed to publish to {}: {}", topic, ex.getMessage());
        });
    }
}
