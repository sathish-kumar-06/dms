package com.dms.dispatch.repository;

import com.dms.dispatch.entity.DispatchAttempt;
import com.dms.dispatch.enums.DispatchStatus;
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
public interface DispatchAttemptRepository extends JpaRepository<DispatchAttempt, UUID> {

    Optional<DispatchAttempt> findByOrderIdAndStatusNot(UUID orderId, DispatchStatus status);

    // Active attempts for scheduler
    @Query("SELECT a FROM DispatchAttempt a WHERE a.status IN ('PENDING','IN_PROGRESS') ORDER BY a.createdAt ASC")
    List<DispatchAttempt> findActiveAttempts();

    // Stale attempts (stuck) — needs escalation
    @Query("""
        SELECT a FROM DispatchAttempt a
        WHERE a.status IN ('PENDING','IN_PROGRESS')
          AND a.createdAt < :threshold
    """)
    List<DispatchAttempt> findStaleAttempts(@Param("threshold") LocalDateTime threshold);

    Page<DispatchAttempt> findByOrderByCreatedAtDesc(Pageable pageable);

    @Query("""
        SELECT a FROM DispatchAttempt a
        WHERE (:status IS NULL OR a.status = :status)
          AND (:city IS NULL OR LOWER(a.city) = LOWER(:city))
          AND (:from IS NULL OR a.createdAt >= :from)
        ORDER BY a.createdAt DESC
    """)
    Page<DispatchAttempt> searchAttempts(
            @Param("status") DispatchStatus status,
            @Param("city") String city,
            @Param("from") LocalDateTime from,
            Pageable pageable
    );

    @Modifying
    @Query("""
        UPDATE DispatchAttempt a SET
            a.status           = :status,
            a.assignedDriverId = :driverId,
            a.assignedAt       = :assignedAt,
            a.completedAt      = :assignedAt
        WHERE a.id = :id
    """)
    void markAssigned(
            @Param("id") UUID id,
            @Param("status") DispatchStatus status,
            @Param("driverId") UUID driverId,
            @Param("assignedAt") LocalDateTime assignedAt
    );

    @Modifying
    @Query("UPDATE DispatchAttempt a SET a.status = :status, a.failureReason = :reason, a.completedAt = CURRENT_TIMESTAMP WHERE a.id = :id")
    void markTerminal(@Param("id") UUID id, @Param("status") DispatchStatus status, @Param("reason") String reason);
}
