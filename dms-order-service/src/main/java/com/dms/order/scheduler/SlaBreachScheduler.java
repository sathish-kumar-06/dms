package com.dms.order.scheduler;

import com.dms.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class SlaBreachScheduler {

    private final OrderService orderService;

    /**
     * Runs every 5 minutes to detect and flag SLA-breached orders.
     * Uses fixedDelay to prevent overlapping runs.
     */
    @Scheduled(fixedDelayString = "300000")
    public void checkSlaBreaches() {
        log.debug("Running SLA breach check...");
        orderService.checkAndMarkSlaBreaches();
    }
}
