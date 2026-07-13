package com.dms.driver.repository;

import com.dms.driver.entity.Vehicle;
import com.dms.driver.enums.VehicleStatus;
import com.dms.driver.enums.VehicleType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {
    Optional<Vehicle> findByPlateNumber(String plateNumber);
    boolean existsByPlateNumber(String plateNumber);
    List<Vehicle> findByStatus(VehicleStatus status);

    @Query("""
        SELECT v FROM Vehicle v
        WHERE (:vendorId IS NULL OR v.vendor.id = :vendorId)
          AND (:vehicleType IS NULL OR v.vehicleType = :vehicleType)
          AND (:status IS NULL OR v.status = :status)
          AND (:hasRefrigeration IS NULL OR v.hasRefrigeration = :hasRefrigeration)
        ORDER BY v.plateNumber
    """)
    Page<Vehicle> searchVehicles(
            @Param("vendorId") UUID vendorId,
            @Param("vehicleType") VehicleType vehicleType,
            @Param("status") VehicleStatus status,
            @Param("hasRefrigeration") Boolean hasRefrigeration,
            Pageable pageable
    );

    @Query("SELECT v FROM Vehicle v WHERE v.insuranceExpiry < :threshold OR v.registrationExpiry < :threshold")
    List<Vehicle> findVehiclesWithExpiringDocs(@Param("threshold") LocalDate threshold);

    @Modifying
    @Query("UPDATE Vehicle v SET v.status = :status WHERE v.id = :id")
    void updateStatus(@Param("id") UUID id, @Param("status") VehicleStatus status);
}
