package com.dms.notification.repository;

import com.dms.notification.entity.NotificationLog;
import com.dms.notification.enums.NotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    // Deduplication check
    @Query("""
        SELECT n FROM NotificationLog n
        WHERE n.dedupKey = :dedupKey
          AND n.createdAt >= :since
          AND n.status IN ('PENDING','SENT','DELIVERED')
    """)
    Optional<NotificationLog> findRecentByDedupKey(
            @Param("dedupKey") String dedupKey,
            @Param("since") LocalDateTime since
    );

    // Retry queue
    @Query("""
        SELECT n FROM NotificationLog n
        WHERE n.status = 'FAILED'
          AND n.attemptCount < n.maxAttempts
          AND n.nextRetryAt <= :now
        ORDER BY n.nextRetryAt ASC
    """)
    List<NotificationLog> findDueRetries(@Param("now") LocalDateTime now);

    // Per-order history
    List<NotificationLog> findByOrderIdOrderByCreatedAtDesc(UUID orderId);

    // Admin search
    @Query("""
        SELECT n FROM NotificationLog n
        WHERE (:status IS NULL OR n.status = :status)
          AND (:channel IS NULL OR n.channel = :channel)
          AND (:orderId IS NULL OR n.orderId = :orderId)
          AND (:from IS NULL OR n.createdAt >= :from)
        ORDER BY n.createdAt DESC
    """)
    Page<NotificationLog> search(
            @Param("status")  NotificationStatus status,
            @Param("channel") com.dms.notification.enums.NotificationChannel channel,
            @Param("orderId") UUID orderId,
            @Param("from")    LocalDateTime from,
            Pageable pageable
    );

    @Modifying
    @Query("DELETE FROM NotificationLog n WHERE n.createdAt < :before")
    void purgeOlderThan(@Param("before") LocalDateTime before);
}
