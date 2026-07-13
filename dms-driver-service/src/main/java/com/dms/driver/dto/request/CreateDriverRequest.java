package com.dms.driver.dto.request;

import com.dms.driver.enums.DriverType;
import jakarta.validation.constraints.*;
import lombok.Data;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class CreateDriverRequest {

    private UUID userId;   // optional — own driver link to auth-service

    private UUID vendorId; // optional — null = own driver

    @NotBlank(message = "Driver code is required")
    @Pattern(regexp = "^[A-Z0-9\\-]{3,20}$", message = "Driver code must be uppercase alphanumeric")
    private String driverCode;

    private DriverType driverType = DriverType.OWN_DRIVER;

    @NotBlank(message = "Full name is required")
    private String fullName;

    private String fullNameAr;

    @NotBlank(message = "Phone is required")
    @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$")
    private String phone;

    private String phoneAlt;

    @Email
    private String email;

    private String nationalId;
    private LocalDate dateOfBirth;
    private String licenseNumber;
    private LocalDate licenseExpiry;
    private String licenseType;
    private String iqamaNumber;
    private LocalDate iqamaExpiry;
    private UUID defaultVehicleId;
    private UUID defaultZoneId;
    private String city;

    @Min(1) @Max(5)
    private Integer maxConcurrentOrders = 1;
}
