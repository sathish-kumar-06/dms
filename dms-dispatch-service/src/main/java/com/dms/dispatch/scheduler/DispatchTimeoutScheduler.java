package com.dms.dispatch.scheduler;

import com.dms.dispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DispatchTimeoutScheduler {

    private final DispatchService dispatchService;

    /** Every 30 seconds — catch timed-out dispatch requests */
    @Scheduled(fixedDelay = 30_000)
    public void processTimeouts() {
        dispatchService.processTimeouts();
    }

    /** Every 15 seconds — expire stale broadcast offers */
    @Scheduled(fixedDelay = 15_000)
    public void processExpiredOffers() {
        dispatchService.processExpiredOffers();
    }
}
