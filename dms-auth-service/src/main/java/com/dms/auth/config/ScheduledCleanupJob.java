package com.dms.auth.config;

import com.dms.auth.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScheduledCleanupJob {

    private final UserSessionRepository sessionRepository;
    private final PasswordResetTokenRepository resetTokenRepository;

    /**
     * Runs every night at 2:00 AM — cleans up expired sessions and reset tokens
     */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void cleanupExpiredData() {
        LocalDateTime now = LocalDateTime.now();

        sessionRepository.deleteExpiredSessions(now);
        resetTokenRepository.deleteExpiredTokens(now);

        log.info("Scheduled cleanup completed at {}", now);
    }
}
