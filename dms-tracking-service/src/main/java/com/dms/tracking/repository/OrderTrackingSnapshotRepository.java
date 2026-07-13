package com.dms.tracking.repository;

import com.dms.tracking.entity.OrderTrackingSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderTrackingSnapshotRepository extends JpaRepository<OrderTrackingSnapshot, UUID> {

    Optional<OrderTrackingSnapshot> findByOrderId(UUID orderId);
    Optional<OrderTrackingSnapshot> findByTrackingCode(String trackingCode);

    @Query("SELECT s FROM OrderTrackingSnapshot s WHERE s.driverId = :driverId AND s.orderStatus NOT IN ('DELIVERED','CANCELLED','RETURNED_TO_STORE')")
    List<OrderTrackingSnapshot> findActiveByDriver(@Param("driverId") UUID driverId);

    // Bulk ETA update for a driver's active orders
    @Modifying
    @Query("""
        UPDATE OrderTrackingSnapshot s SET
            s.driverLat       = :lat,
            s.driverLon       = :lon,
            s.driverSpeedKmh  = :speed,
            s.driverHeading   = :heading,
            s.driverLocationAt = CURRENT_TIMESTAMP
        WHERE s.driverId = :driverId
          AND s.orderStatus NOT IN ('DELIVERED','CANCELLED','RETURNED_TO_STORE')
    """)
    void updateDriverLocation(
            @Param("driverId") UUID driverId,
            @Param("lat") java.math.BigDecimal lat,
            @Param("lon") java.math.BigDecimal lon,
            @Param("speed") java.math.BigDecimal speed,
            @Param("heading") java.math.BigDecimal heading
    );
}
