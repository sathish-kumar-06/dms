package com.dms.driver.dto.response;

import com.dms.driver.entity.Driver;
import com.dms.driver.enums.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DriverResponse {

    private UUID id;
    private String driverCode;
    private DriverType driverType;
    private UUID vendorId;
    private String vendorName;
    private UUID userId;

    // Personal
    private String fullName;
    private String fullNameAr;
    private String phone;
    private String phoneAlt;
    private String email;
    private String profilePhotoUrl;
    private LocalDate dateOfBirth;

    // Docs
    private String licenseNumber;
    private LocalDate licenseExpiry;
    private String iqamaNumber;
    private LocalDate iqamaExpiry;

    // Assignment
    private UUID defaultVehicleId;
    private String defaultVehiclePlate;
    private UUID defaultZoneId;
    private String city;

    // Availability
    private AvailabilityStatus availabilityStatus;
    private DriverStatus driverStatus;
    private UUID currentOrderId;
    private Integer activeOrderCount;
    private Integer maxConcurrentOrders;

    // Performance
    private Integer totalDeliveries;
    private Integer successfulDeliveries;
    private Integer failedDeliveries;
    private BigDecimal avgRating;
    private Integer ratingCount;
    private Double successRate;

    // Shift
    private LocalDateTime shiftStartAt;
    private LocalDateTime lastActiveAt;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static DriverResponse from(Driver d) {
        return DriverResponse.builder()
                .id(d.getId())
                .driverCode(d.getDriverCode())
                .driverType(d.getDriverType())
                .vendorId(d.getVendor() != null ? d.getVendor().getId() : null)
                .vendorName(d.getVendor() != null ? d.getVendor().getVendorName() : null)
                .userId(d.getUserId())
                .fullName(d.getFullName())
                .fullNameAr(d.getFullNameAr())
                .phone(d.getPhone())
                .phoneAlt(d.getPhoneAlt())
                .email(d.getEmail())
                .profilePhotoUrl(d.getProfilePhotoUrl())
                .dateOfBirth(d.getDateOfBirth())
                .licenseNumber(d.getLicenseNumber())
                .licenseExpiry(d.getLicenseExpiry())
                .iqamaNumber(d.getIqamaNumber())
                .iqamaExpiry(d.getIqamaExpiry())
                .defaultVehicleId(d.getDefaultVehicle() != null ? d.getDefaultVehicle().getId() : null)
                .defaultVehiclePlate(d.getDefaultVehicle() != null ? d.getDefaultVehicle().getPlateNumber() : null)
                .defaultZoneId(d.getDefaultZoneId())
                .city(d.getCity())
                .availabilityStatus(d.getAvailabilityStatus())
                .driverStatus(d.getDriverStatus())
                .currentOrderId(d.getCurrentOrderId())
                .activeOrderCount(d.getActiveOrderCount())
                .maxConcurrentOrders(d.getMaxConcurrentOrders())
                .totalDeliveries(d.getTotalDeliveries())
                .successfulDeliveries(d.getSuccessfulDeliveries())
                .failedDeliveries(d.getFailedDeliveries())
                .avgRating(d.getAvgRating())
                .ratingCount(d.getRatingCount())
                .successRate(d.getSuccessRate())
                .shiftStartAt(d.getShiftStartAt())
                .lastActiveAt(d.getLastActiveAt())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}
