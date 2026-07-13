package com.dms.store.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
public class UpdateZoneRequest {
    @Size(max = 150)
    private String zoneName;
    @Size(max = 150)
    private String zoneNameAr;
    private String city;
    private String country;
    private Map<String, Object> polygonCoordinates;
    @DecimalMin("-90.0")  @DecimalMax("90.0")
    private BigDecimal centerLatitude;
    @DecimalMin("-180.0") @DecimalMax("180.0")
    private BigDecimal centerLongitude;
}
