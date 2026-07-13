package com.dms.oms.scheduler;

import com.dms.oms.entity.OmsStatusCallback;
import com.dms.oms.repository.OmsStatusCallbackRepository;
import com.dms.oms.service.OmsCallbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class CallbackRetryScheduler {

    private final OmsStatusCallbackRepository callbackRepository;
    private final OmsCallbackService callbackService;

    /**
     * Every 60 seconds — find all callbacks due for retry and fire them.
     * Uses fixedDelay so overlapping runs never happen.
     */
    @Scheduled(fixedDelayString = "60000")
    @Transactional
    public void retryPendingCallbacks() {
        List<OmsStatusCallback> pending = callbackRepository
                .findPendingRetries(LocalDateTime.now());

        if (pending.isEmpty()) return;

        log.info("Retry scheduler: found {} pending callbacks", pending.size());

        for (OmsStatusCallback callback : pending) {
            try {
                callbackService.retryCallback(callback.getId());
            } catch (Exception e) {
                log.error("Retry failed for callbackId={}: {}",
                        callback.getId(), e.getMessage());
            }
        }
    }
}
