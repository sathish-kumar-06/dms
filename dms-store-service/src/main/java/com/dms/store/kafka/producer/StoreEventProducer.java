package com.dms.store.kafka.producer;

import com.dms.store.entity.Store;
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
public class StoreEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.store-events}")
    private String storeEventsTopic;

    @Value("${app.kafka.topics.zone-events}")
    private String zoneEventsTopic;

    // Generic methods used by service layer
    public void publishStoreEvent(String eventType, String partitionKey, Map<String, Object> data) {
        publishRaw(storeEventsTopic, eventType, partitionKey, data);
    }

    public void publishZoneEvent(String eventType, String partitionKey, Map<String, Object> data) {
        publishRaw(zoneEventsTopic, eventType, partitionKey, data);
    }

    private void publishRaw(String topic, String eventType, String key, Map<String, Object> data) {
        try {
            Map<String, Object> event = new HashMap<>(data);
            event.put("eventId",    UUID.randomUUID().toString());
            event.put("eventType",  "dms.store." + eventType.toLowerCase());
            event.put("source",     "store-service");
            event.put("occurredAt", LocalDateTime.now().toString());
            kafkaTemplate.send(topic, key, event);
            log.debug("Published {}", eventType);
        } catch (Exception e) {
            log.warn("Failed to publish event {}: {}", eventType, e.getMessage());
        }
    }

    public void publishStoreCreated(Store store) {
        publish("dms.store.created", store);
    }

    public void publishStoreUpdated(Store store) {
        publish("dms.store.updated", store);
    }

    public void publishStoreStatusChanged(Store store) {
        publish("dms.store.status.changed", store);
    }

    private void publish(String eventType, Store store) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventId",       UUID.randomUUID().toString());
            event.put("eventType",     eventType);
            event.put("source",        "store-service");
            event.put("occurredAt",    LocalDateTime.now().toString());
            event.put("storeId",       store.getId().toString());
            event.put("storeCode",     store.getStoreCode());
            event.put("storeName",     store.getStoreName());
            event.put("zoneId",        store.getZone() != null ? store.getZone().getId().toString() : null);
            event.put("zoneCode",      store.getZone() != null ? store.getZone().getZoneCode() : null);
            event.put("status",        store.getStatus().name());
            event.put("city",          store.getCity());
            event.put("latitude",      store.getLatitude());
            event.put("longitude",     store.getLongitude());

            kafkaTemplate.send(storeEventsTopic, store.getStoreCode(), event);
            log.debug("Published {}: {}", eventType, store.getStoreCode());
        } catch (Exception e) {
            log.warn("Failed to publish store event {}: {}", eventType, e.getMessage());
        }
    }
}
