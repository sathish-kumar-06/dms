package com.dms.dispatch.kafka.consumer;

import com.dms.dispatch.service.DriverCandidate;
import com.dms.dispatch.service.DriverCandidateCache;
import com.dms.dispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Maintains the Redis DriverCandidateCache by listening to:
 *   - dms.driver.events     → availability changes (ONLINE/OFFLINE)
 *   - dms.order.status.changed → CANCELLED orders trigger dispatch cancellation
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DriverEventConsumer {

    private final DriverCandidateCache cache;
    private final DispatchService dispatchService;

    @KafkaListener(
            topics = "${app.kafka.topics.driver-events}",
            groupId = "dms-dispatch-service-group"
    )
    public void onDriverEvent(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        String eventType = (String) event.get("eventType");
        String city      = (String) event.get("city");
        String driverIdStr = (String) event.get("driverId");
        if (driverIdStr == null) return;
        UUID driverId = UUID.fromString(driverIdStr);

        try {
            if ("dms.driver.availability.changed".equals(eventType)) {
                String avail = (String) event.get("availabilityStatus");

                if ("ONLINE".equals(avail)) {
                    // Add / refresh in cache
                    DriverCandidate candidate = DriverCandidate.builder()
                            .driverId(driverId)
                            .driverCode((String) event.get("driverCode"))
                            .driverType((String) event.get("driverType"))
                            .vendorId(parseUuid((String) event.get("vendorId")))
                            .avgRating(parseDouble(event.get("avgRating"), 3.0))
                            .successRate(parseDouble(event.get("successRate"), 90.0))
                            .hasRefrigeration(parseBoolean(event.get("hasRefrigeration"), false))
                            .maxPayloadKg(parseDouble(event.get("maxPayloadKg"), 30.0))
                            .build();
                    cache.upsertDriver(city, candidate);
                    log.debug("Driver {} ONLINE in {}", candidate.getDriverCode(), city);

                } else if ("OFFLINE".equals(avail) || "BUSY".equals(avail)) {
                    cache.removeDriver(city, driverId);
                    log.debug("Driver {} removed from {} cache ({})", driverId, city, avail);
                }
            }
        } catch (Exception e) {
            log.error("Failed to process driver event at offset {}: {}", offset, e.getMessage());
        }
    }

    @KafkaListener(
            topics = "${app.kafka.topics.order-status-changed}",
            groupId = "dms-dispatch-service-group"
    )
    public void onOrderStatusChanged(@Payload Map<String, Object> event) {
        String status = (String) event.get("status");
        String orderIdStr = (String) event.get("orderId");
        if (orderIdStr == null) return;

        if ("CANCELLED".equals(status)) {
            try {
                dispatchService.cancelAttempt(UUID.fromString(orderIdStr), "Order cancelled upstream");
            } catch (Exception e) {
                log.error("Failed to cancel dispatch for order {}: {}", orderIdStr, e.getMessage());
            }
        }
    }

    private UUID parseUuid(String s) {
        if (s == null) return null; try { return UUID.fromString(s); } catch (Exception e) { return null; }
    }
    private double parseDouble(Object v, double def) {
        if (v == null) return def; try { return Double.parseDouble(v.toString()); } catch (Exception e) { return def; }
    }
    private boolean parseBoolean(Object v, boolean def) {
        if (v == null) return def; return Boolean.parseBoolean(v.toString());
    }
}
