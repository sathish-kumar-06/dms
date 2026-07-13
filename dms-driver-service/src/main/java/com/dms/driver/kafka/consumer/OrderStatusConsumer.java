package com.dms.driver.kafka.consumer;

import com.dms.driver.service.DriverService;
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
public class OrderStatusConsumer {

    private final DriverService driverService;

    /**
     * Listens on dms.order.status.changed — reacts to statuses that affect driver state:
     *   DRIVER_ASSIGNED → increment active count, set BUSY
     *   DELIVERED / CANCELLED / RETURNED_TO_STORE → decrement count, set back to ONLINE
     */
    @KafkaListener(
            topics   = "${app.kafka.topics.order-status-changed}",
            groupId  = "dms-driver-service-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void onOrderStatusChanged(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        try {
            String status   = (String) event.get("status");
            String driverIdStr = (String) event.get("driverId");
            String orderIdStr  = (String) event.get("orderId");

            if (driverIdStr == null) return;  // pre-assignment events have no driver

            UUID driverId = UUID.fromString(driverIdStr);
            UUID orderId  = orderIdStr != null ? UUID.fromString(orderIdStr) : null;

            switch (status) {
                case "DRIVER_ASSIGNED" -> {
                    if (orderId != null) driverService.onOrderAssigned(driverId, orderId);
                }
                case "DELIVERED" -> driverService.onOrderCompleted(driverId, true);
                case "CANCELLED", "RETURNED_TO_STORE" ->
                        driverService.onOrderCompleted(driverId, false);
                case "DELIVERY_FAILED" ->
                        // Don't decrement yet — order may be retried
                        log.debug("Delivery failed for driver {}, awaiting retry decision", driverId);
                default -> { /* other statuses don't affect driver state */ }
            }
        } catch (Exception e) {
            log.error("Failed to process order status event at offset {}: {}", offset, e.getMessage());
        }
    }
}
