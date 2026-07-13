package com.dms.oms.kafka.consumer;

import com.dms.oms.enums.OrderStatus;
import com.dms.oms.service.OmsCallbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OmsCallbackConsumer {

    private final OmsCallbackService callbackService;

    /**
     * Listens for status update events that need to be relayed back to OMS.
     * This consumer fires whenever any DMS service publishes an order status change.
     */
    @KafkaListener(
            topics   = "${app.kafka.topics.oms-callback-send}",
            groupId  = "dms-oms-bridge-callback-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onCallbackSend(
            @Payload Map<String, Object> message,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        log.debug("Received callback event from topic={}, partition={}, offset={}", topic, partition, offset);

        try {
            Map<String, Object> payload = extractPayload(message);

            String omsOrderId  = (String) payload.get("omsOrderId");
            String dmsOrderStr = (String) payload.get("dmsOrderId");
            String statusStr   = (String) payload.get("status");

            if (omsOrderId == null || statusStr == null) {
                log.warn("Skipping callback event — missing omsOrderId or status");
                return;
            }

            UUID dmsOrderId = dmsOrderStr != null ? UUID.fromString(dmsOrderStr) : null;
            OrderStatus status = OrderStatus.valueOf(statusStr);

            callbackService.sendCallback(omsOrderId, dmsOrderId, status, payload);

        } catch (Exception e) {
            log.error("Failed to process callback event: {}", e.getMessage(), e);
            // Don't throw — prevent poison pill, let it be retried via scheduler
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractPayload(Map<String, Object> message) {
        // Event envelope has a "payload" key; if not, the whole message IS the payload
        Object payloadObj = message.get("payload");
        if (payloadObj instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return message;
    }
}
