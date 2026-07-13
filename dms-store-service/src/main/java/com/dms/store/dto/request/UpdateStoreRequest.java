package com.dms.store.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalTime;

@Data
public class UpdateStoreRequest {
    @Size(max = 200) private String storeName;
    @Size(max = 200) private String storeNameAr;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    @DecimalMin("-90.0")  @DecimalMax("90.0")
    private BigDecimal latitude;
    @DecimalMin("-180.0") @DecimalMax("180.0")
    private BigDecimal longitude;
    private String primaryContactName;
    @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$") private String contactPhone;
    @Email private String contactEmail;
    private LocalTime openingTime;
    private LocalTime closingTime;
    private String[] workingDays;
    @Min(1) @Max(120) private Integer avgPrepTimeMinutes;
    @Min(1) @Max(5000) private Integer maxDailyOrders;
}
