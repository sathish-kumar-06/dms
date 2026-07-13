package com.dms.driver.dto.request;

import com.dms.driver.enums.VehicleType;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class CreateVehicleRequest {

    private UUID vendorId;

    @NotBlank
    private String plateNumber;

    private VehicleType vehicleType = VehicleType.MOTORCYCLE;
    private String brand;
    private String model;
    private Integer year;
    private String color;
    private BigDecimal maxPayloadKg;
    private Boolean hasRefrigeration = false;
    private LocalDate insuranceExpiry;
    private LocalDate registrationExpiry;
}
