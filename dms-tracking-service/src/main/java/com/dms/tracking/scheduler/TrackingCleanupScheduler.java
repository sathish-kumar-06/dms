package com.dms.tracking.scheduler;

import com.dms.tracking.repository.TrackingEventRepository;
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
public class TrackingCleanupScheduler {

    private final TrackingEventRepository eventRepository;

    @Value("${app.tracking.history-retention-days:90}")
    private int retentionDays;

    /**
     * Every Sunday at 03:00 — purge tracking events older than retention window.
     * Location pings accumulate fast (up to 1/min per driver) so this is important.
     */
    @Scheduled(cron = "0 0 3 * * SUN")
    @Transactional
    public void purgeOldEvents() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        eventRepository.purgeOlderThan(cutoff);
        log.info("Purged tracking events older than {} days (before {})", retentionDays, cutoff);
    }
}
