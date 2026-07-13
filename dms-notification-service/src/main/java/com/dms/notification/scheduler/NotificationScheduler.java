package com.dms.notification.scheduler;

import com.dms.notification.repository.NotificationLogRepository;
import com.dms.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationScheduler {

    private final NotificationService notificationService;
    private final NotificationLogRepository logRepository;

    @Value("${app.notification.retention-days:90}")
    private int retentionDays;

    /**
     * Every 30 seconds — retry FAILED notifications whose next_retry_at has passed.
     * Exponential back-off: 30s → 60s → 120s.
     */
    @Scheduled(fixedDelay = 30_000)
    public void retryFailedNotifications() {
        notificationService.retryFailed();
    }

    /**
     * Every Sunday at 02:00 — purge old notification logs.
     * SMS/push can accumulate quickly; 90-day default is a good balance.
     */
    @Scheduled(cron = "0 0 2 * * SUN")
    @Transactional
    public void purgeOldLogs() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        logRepository.purgeOlderThan(cutoff);
        log.info("Purged notification logs older than {} days", retentionDays);
    }
}
