package com.dms.store.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
public class CreateZoneRequest {

    @NotBlank(message = "Zone code is required")
    @Pattern(regexp = "^[A-Z0-9\\-]{3,30}$", message = "Zone code: uppercase letters, digits, hyphens only")
    private String zoneCode;

    @NotBlank(message = "Zone name is required")
    @Size(max = 150)
    private String zoneName;

    @Size(max = 150)
    private String zoneNameAr;

    @NotBlank(message = "City is required")
    private String city;

    private String country = "SA";

    private Map<String, Object> polygonCoordinates;

    @DecimalMin("-90.0")  @DecimalMax("90.0")
    private BigDecimal centerLatitude;

    @DecimalMin("-180.0") @DecimalMax("180.0")
    private BigDecimal centerLongitude;
}
