package com.dms.driver.repository;

import com.dms.driver.entity.DriverLocationHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface DriverLocationHistoryRepository extends JpaRepository<DriverLocationHistory, UUID> {

    @Query("""
        SELECT h FROM DriverLocationHistory h
        WHERE h.driver.id = :driverId
        ORDER BY h.recordedAt DESC
    """)
    List<DriverLocationHistory> findRecentByDriver(@Param("driverId") UUID driverId, Pageable pageable);

    @Query("""
        SELECT h FROM DriverLocationHistory h
        WHERE h.driver.id = :driverId
          AND h.orderId = :orderId
        ORDER BY h.recordedAt ASC
    """)
    List<DriverLocationHistory> findByDriverAndOrder(
            @Param("driverId") UUID driverId,
            @Param("orderId") UUID orderId
    );

    @Query("DELETE FROM DriverLocationHistory h WHERE h.recordedAt < :before")
    @org.springframework.data.jpa.repository.Modifying
    void deleteOlderThan(@Param("before") LocalDateTime before);
}
