package com.dms.dispatch.kafka.consumer;

import com.dms.dispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Consumes dms.dispatch.requested — published by Order Service when READY_TO_DISPATCH.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DispatchRequestConsumer {

    private final DispatchService dispatchService;

    @KafkaListener(
            topics = "${app.kafka.topics.dispatch-requested}",
            groupId = "dms-dispatch-service-group"
    )
    public void onDispatchRequested(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        log.debug("Dispatch request received at offset={}", offset);
        try {
            dispatchService.createAttempt(event);
        } catch (Exception e) {
            log.error("Failed to process dispatch.requested: {}", e.getMessage(), e);
        }
    }
}
