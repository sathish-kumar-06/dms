package com.dms.oms.kafka.producer;

import lombok.*;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Standard Kafka event envelope — wraps every event published from OMS Bridge
 */
@Data
@Builder
public class KafkaEvent {

    private String eventId;
    private String eventType;
    private String eventVersion;
    private LocalDateTime occurredAt;
    private String source;
    private String correlationId;
    private String partitionKey;
    private Map<String, Object> payload;

    public static KafkaEvent of(String eventType, String partitionKey, Map<String, Object> payload) {
        return KafkaEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .eventVersion("1.0")
                .occurredAt(LocalDateTime.now())
                .source("oms-bridge-service")
                .correlationId(UUID.randomUUID().toString())
                .partitionKey(partitionKey)
                .payload(payload)
                .build();
    }
}
