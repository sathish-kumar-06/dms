package com.dms.driver.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.util.UUID;

@Data
public class UpdateLocationRequest {

    @NotNull(message = "Latitude is required")
    @DecimalMin("-90.0") @DecimalMax("90.0")
    private BigDecimal latitude;

    @NotNull(message = "Longitude is required")
    @DecimalMin("-180.0") @DecimalMax("180.0")
    private BigDecimal longitude;

    private BigDecimal accuracyM;
    private BigDecimal speedKmh;

    @DecimalMin("0.0") @DecimalMax("360.0")
    private BigDecimal heading;

    private UUID orderId;    // which order the driver is currently serving
}
