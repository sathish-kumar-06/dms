package com.dms.driver.dto.response;

import com.dms.driver.entity.Vehicle;
import com.dms.driver.enums.VehicleStatus;
import com.dms.driver.enums.VehicleType;
import lombok.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Data @Builder
public class VehicleResponse {
    private UUID id;
    private UUID vendorId;
    private String vendorName;
    private String plateNumber;
    private VehicleType vehicleType;
    private String brand;
    private String model;
    private Integer year;
    private String color;
    private BigDecimal maxPayloadKg;
    private Boolean hasRefrigeration;
    private VehicleStatus status;
    private LocalDate insuranceExpiry;
    private LocalDate registrationExpiry;
    private Boolean isExpiringSoon;
    private LocalDateTime createdAt;

    public static VehicleResponse from(Vehicle v) {
        return VehicleResponse.builder()
                .id(v.getId())
                .vendorId(v.getVendor() != null ? v.getVendor().getId() : null)
                .vendorName(v.getVendor() != null ? v.getVendor().getVendorName() : null)
                .plateNumber(v.getPlateNumber())
                .vehicleType(v.getVehicleType())
                .brand(v.getBrand())
                .model(v.getModel())
                .year(v.getYear())
                .color(v.getColor())
                .maxPayloadKg(v.getMaxPayloadKg())
                .hasRefrigeration(v.getHasRefrigeration())
                .status(v.getStatus())
                .insuranceExpiry(v.getInsuranceExpiry())
                .registrationExpiry(v.getRegistrationExpiry())
                .isExpiringSoon(v.isExpiringSoon(30))
                .createdAt(v.getCreatedAt())
                .build();
    }
}
