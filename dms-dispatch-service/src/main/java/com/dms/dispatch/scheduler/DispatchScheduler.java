package com.dms.dispatch.scheduler;

import com.dms.dispatch.enums.DispatchStatus;
import com.dms.dispatch.repository.DispatchAttemptRepository;
import com.dms.dispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class DispatchScheduler {

    private final DispatchService dispatchService;
    private final DispatchAttemptRepository attemptRepository;

    /**
     * Every 30 seconds: expire timed-out offers and trigger next auto rounds.
     */
    @Scheduled(fixedDelay = 30_000)
    public void processExpiredOffers() {
        dispatchService.processExpiredOffers();
    }

    /**
     * Every 10 minutes: find attempts stuck for > 30 min and escalate them.
     */
    @Scheduled(fixedDelay = 600_000)
    @Transactional
    public void escalateStaleAttempts() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(30);
        var stale = attemptRepository.findStaleAttempts(threshold);
        stale.forEach(attempt -> {
            attemptRepository.markTerminal(attempt.getId(),
                    DispatchStatus.ESCALATED, "Stale — no assignment after 30 minutes");
            log.warn("Escalated stale dispatch attempt {} for order {}",
                    attempt.getId(), attempt.getTrackingCode());
        });
    }
}
