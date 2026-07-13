package com.dms.dispatch.repository;

import com.dms.dispatch.entity.DispatchRequest;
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
public interface DispatchRequestRepository extends JpaRepository<DispatchRequest, UUID> {

    Optional<DispatchRequest> findByOrderId(UUID orderId);
    Optional<DispatchRequest> findByOrderTrackingCode(String trackingCode);

    // Active (non-terminal) dispatches to poll for timeouts
    @Query("""
        SELECT d FROM DispatchRequest d
        WHERE d.status IN ('PENDING','SEARCHING','OFFERED')
          AND d.timeoutAt <= :now
    """)
    List<DispatchRequest> findTimedOut(@Param("now") LocalDateTime now);

    // All active dispatches for a driver (for dashboard)
    @Query("SELECT d FROM DispatchRequest d WHERE d.assignedDriverId = :driverId AND d.status = 'ACCEPTED'")
    List<DispatchRequest> findActiveByDriver(@Param("driverId") UUID driverId);

    // Rich search for admin/dispatcher console
    @Query("""
        SELECT d FROM DispatchRequest d
        WHERE (:status IS NULL OR d.status = :status)
          AND (:city IS NULL OR LOWER(d.city) = LOWER(:city))
          AND (:driverId IS NULL OR d.assignedDriverId = :driverId)
          AND (:from IS NULL OR d.requestedAt >= :from)
          AND (:to IS NULL OR d.requestedAt <= :to)
          AND (:search IS NULL OR
               LOWER(d.orderTrackingCode)   LIKE LOWER(CONCAT('%',:search,'%')) OR
               LOWER(d.storeCode)           LIKE LOWER(CONCAT('%',:search,'%')) OR
               LOWER(d.assignedDriverCode)  LIKE LOWER(CONCAT('%',:search,'%')))
        ORDER BY d.requestedAt DESC
    """)
    Page<DispatchRequest> search(
            @Param("status")   DispatchStatus status,
            @Param("city")     String city,
            @Param("driverId") UUID driverId,
            @Param("from")     LocalDateTime from,
            @Param("to")       LocalDateTime to,
            @Param("search")   String search,
            Pageable pageable
    );

    @Modifying
    @Query("UPDATE DispatchRequest d SET d.status = :status, d.failureReason = :reason WHERE d.id = :id")
    void updateStatus(
            @Param("id") UUID id,
            @Param("status") DispatchStatus status,
            @Param("reason") String reason
    );

    // Analytics
    @Query("""
        SELECT d.status, COUNT(d) FROM DispatchRequest d
        WHERE d.requestedAt >= :from
        GROUP BY d.status
    """)
    List<Object[]> countByStatus(@Param("from") LocalDateTime from);

    @Query("""
        SELECT AVG(EXTRACT(EPOCH FROM (d.acceptedAt - d.requestedAt)))
        FROM DispatchRequest d
        WHERE d.status = 'ACCEPTED'
          AND d.acceptedAt IS NOT NULL
          AND d.requestedAt >= :from
    """)
    Double avgAcceptanceTimeSeconds(@Param("from") LocalDateTime from);
}
