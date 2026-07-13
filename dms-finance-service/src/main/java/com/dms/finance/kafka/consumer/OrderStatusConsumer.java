package com.dms.finance.kafka.consumer;

import com.dms.finance.service.FinanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderStatusConsumer {

    private final FinanceService financeService;

    private static final Set<String> CREATE_STATUSES = Set.of(
            "OMS_RECEIVED", "STORE_NOTIFIED", "PACKAGE_READY"
    );

    @KafkaListener(
            topics  = "${app.kafka.topics.order-status-changed}",
            groupId = "dms-finance-service-group"
    )
    public void onOrderStatusChanged(
            @Payload Map<String, Object> event,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        String status = (String) event.get("status");
        if (status == null) return;

        try {
            if (CREATE_STATUSES.contains(status)) {
                financeService.onOrderCreated(event);
            } else if ("DRIVER_ASSIGNED".equals(status)) {
                financeService.onDriverAssigned(event);
            } else if ("DELIVERED".equals(status)) {
                financeService.onOrderDelivered(event);
            }
        } catch (Exception e) {
            log.error("Failed to process order status {} at offset {}: {}", status, offset, e.getMessage(), e);
        }
    }
}
