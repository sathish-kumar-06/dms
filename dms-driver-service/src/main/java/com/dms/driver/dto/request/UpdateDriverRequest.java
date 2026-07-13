package com.dms.driver.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.time.LocalDate;
import java.util.UUID;

@Data
public class UpdateDriverRequest {
    private String fullName;
    private String fullNameAr;
    @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$")
    private String phoneAlt;
    @Email
    private String email;
    private String licenseNumber;
    private LocalDate licenseExpiry;
    private String iqamaNumber;
    private LocalDate iqamaExpiry;
    private UUID defaultVehicleId;
    private UUID defaultZoneId;
    private String city;
    @Min(1) @Max(5)
    private Integer maxConcurrentOrders;
}
