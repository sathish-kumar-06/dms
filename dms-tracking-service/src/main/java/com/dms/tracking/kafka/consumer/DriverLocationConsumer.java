package com.dms.tracking.kafka.consumer;

import com.dms.tracking.service.TrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes dms.driver.location — the high-frequency GPS ping topic.
 * Partitioned by driverId (20 partitions) so all pings for one driver
 * are processed in order by the same consumer instance.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DriverLocationConsumer {

    private final TrackingService trackingService;

    @KafkaListener(
            topics        = "${app.kafka.topics.driver-location}",
            groupId       = "dms-tracking-service-group",
            concurrency   = "5"       // 5 consumer threads — tune to partition count
    )
    public void onDriverLocationUpdate(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        try {
            trackingService.onDriverLocationUpdate(event);
        } catch (Exception e) {
            log.error("Failed to process driver location at offset {}: {}", offset, e.getMessage());
        }
    }
}
