package com.dms.tracking.repository;

import com.dms.tracking.entity.TrackingEvent;
import com.dms.tracking.enums.TrackingEventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface TrackingEventRepository extends JpaRepository<TrackingEvent, UUID> {

    List<TrackingEvent> findByOrderIdOrderByOccurredAtAsc(UUID orderId);
    List<TrackingEvent> findByTrackingCodeOrderByOccurredAtAsc(String trackingCode);

    // Customer-visible timeline (exclude noisy LOCATION_UPDATED pings)
    @Query("""
        SELECT e FROM TrackingEvent e
        WHERE e.orderId = :orderId
          AND e.eventType <> 'LOCATION_UPDATED'
        ORDER BY e.occurredAt ASC
    """)
    List<TrackingEvent> findTimelineByOrderId(@Param("orderId") UUID orderId);

    // Last N location pings (for route polyline)
    @Query("""
        SELECT e FROM TrackingEvent e
        WHERE e.orderId = :orderId AND e.eventType = 'LOCATION_UPDATED'
        ORDER BY e.occurredAt DESC
    """)
    List<TrackingEvent> findLocationPings(@Param("orderId") UUID orderId,
                                          org.springframework.data.domain.Pageable pageable);

    @Modifying
    @Query("DELETE FROM TrackingEvent e WHERE e.occurredAt < :before")
    void purgeOlderThan(@Param("before") LocalDateTime before);
}
