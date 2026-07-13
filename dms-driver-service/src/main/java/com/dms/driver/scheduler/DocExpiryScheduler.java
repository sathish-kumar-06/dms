package com.dms.driver.scheduler;

import com.dms.driver.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class DocExpiryScheduler {

    private final DriverRepository driverRepository;
    private final VehicleRepository vehicleRepository;
    private final DriverLocationHistoryRepository locationHistoryRepository;

    /**
     * Daily check — log drivers whose license or iqama has expired.
     * In a full system this would also push notifications.
     */
    @Scheduled(cron = "0 0 6 * * *")   // 06:00 every day
    @Transactional
    public void checkExpiredDocuments() {
        var expired = driverRepository.findDriversWithExpiredDocs();
        if (!expired.isEmpty()) {
            log.warn("Found {} drivers with expired documents:", expired.size());
            expired.forEach(d -> log.warn("  Driver {} — license: {} iqama: {}",
                    d.getDriverCode(), d.getLicenseExpiry(), d.getIqamaExpiry()));
        }

        var expiring = vehicleRepository.findVehiclesWithExpiringDocs(LocalDate.now().plusDays(30));
        if (!expiring.isEmpty()) {
            log.warn("Found {} vehicles with docs expiring within 30 days", expiring.size());
        }
    }

    /**
     * Weekly cleanup — remove GPS history older than 90 days.
     */
    @Scheduled(cron = "0 0 2 * * SUN")  // 02:00 every Sunday
    @Transactional
    public void purgeOldLocationHistory() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(90);
        locationHistoryRepository.deleteOlderThan(cutoff);
        log.info("Purged driver location history older than {}", cutoff);
    }
}
