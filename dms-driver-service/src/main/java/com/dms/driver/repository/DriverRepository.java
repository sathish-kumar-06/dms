package com.dms.driver.repository;

import com.dms.driver.entity.Driver;
import com.dms.driver.enums.AvailabilityStatus;
import com.dms.driver.enums.DriverStatus;
import com.dms.driver.enums.DriverType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DriverRepository extends JpaRepository<Driver, UUID> {

    Optional<Driver> findByDriverCode(String driverCode);
    Optional<Driver> findByPhone(String phone);
    Optional<Driver> findByUserId(UUID userId);
    boolean existsByDriverCode(String driverCode);
    boolean existsByPhone(String phone);

    // Available drivers for dispatch in a city
    @Query("""
        SELECT d FROM Driver d
        WHERE d.driverStatus = 'ACTIVE'
          AND d.availabilityStatus = 'ONLINE'
          AND d.activeOrderCount < d.maxConcurrentOrders
          AND (:city IS NULL OR LOWER(d.city) = LOWER(:city))
          AND (:driverType IS NULL OR d.driverType = :driverType)
        ORDER BY d.avgRating DESC, d.successfulDeliveries DESC
    """)
    List<Driver> findAvailableDrivers(
            @Param("city") String city,
            @Param("driverType") DriverType driverType
    );

    // Rich admin search
    @Query("""
        SELECT d FROM Driver d
        WHERE (:vendorId IS NULL OR d.vendor.id = :vendorId)
          AND (:driverType IS NULL OR d.driverType = :driverType)
          AND (:driverStatus IS NULL OR d.driverStatus = :driverStatus)
          AND (:availabilityStatus IS NULL OR d.availabilityStatus = :availabilityStatus)
          AND (:city IS NULL OR LOWER(d.city) = LOWER(:city))
          AND (:search IS NULL OR
               LOWER(d.fullName)    LIKE LOWER(CONCAT('%', :search, '%')) OR
               LOWER(d.driverCode)  LIKE LOWER(CONCAT('%', :search, '%')) OR
               LOWER(d.phone)       LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY d.fullName
    """)
    Page<Driver> searchDrivers(
            @Param("vendorId")           UUID vendorId,
            @Param("driverType")         DriverType driverType,
            @Param("driverStatus")       DriverStatus driverStatus,
            @Param("availabilityStatus") AvailabilityStatus availabilityStatus,
            @Param("city")               String city,
            @Param("search")             String search,
            Pageable pageable
    );

    @Modifying
    @Query("UPDATE Driver d SET d.availabilityStatus = :status, d.lastActiveAt = CURRENT_TIMESTAMP WHERE d.id = :id")
    void updateAvailability(@Param("id") UUID id, @Param("status") AvailabilityStatus status);

    @Modifying
    @Query("UPDATE Driver d SET d.activeOrderCount = d.activeOrderCount + :delta WHERE d.id = :id")
    void adjustActiveOrderCount(@Param("id") UUID id, @Param("delta") int delta);

    @Modifying
    @Query("""
        UPDATE Driver d SET
            d.totalDeliveries       = d.totalDeliveries + 1,
            d.successfulDeliveries  = d.successfulDeliveries + :successDelta,
            d.failedDeliveries      = d.failedDeliveries + :failDelta,
            d.activeOrderCount      = GREATEST(d.activeOrderCount - 1, 0),
            d.availabilityStatus    = CASE
                WHEN (d.activeOrderCount - 1) <= 0 THEN 'ONLINE'
                ELSE d.availabilityStatus END
        WHERE d.id = :id
    """)
    void recordDeliveryOutcome(
            @Param("id") UUID id,
            @Param("successDelta") int successDelta,
            @Param("failDelta") int failDelta
    );

    @Modifying
    @Query("""
        UPDATE Driver d SET
            d.avgRating   = (d.avgRating * d.ratingCount + :newRating) / (d.ratingCount + 1),
            d.ratingCount = d.ratingCount + 1
        WHERE d.id = :id
    """)
    void addRating(@Param("id") UUID id, @Param("newRating") double newRating);

    // Drivers with expired / expiring docs
    @Query("""
        SELECT DISTINCT d FROM Driver d
        WHERE d.driverStatus = 'ACTIVE'
          AND (d.licenseExpiry < CURRENT_DATE OR d.iqamaExpiry < CURRENT_DATE)
    """)
    List<Driver> findDriversWithExpiredDocs();
}
