package com.dms.store.dto.request;

import com.dms.store.enums.StoreType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

@Data
public class CreateStoreRequest {

    @NotBlank(message = "Store code is required")
    @Pattern(regexp = "^[A-Z0-9\\-]{3,50}$", message = "Store code: uppercase letters, digits, hyphens only")
    private String storeCode;

    @NotBlank(message = "Store name is required")
    @Size(max = 200)
    private String storeName;

    @Size(max = 200)
    private String storeNameAr;

    private StoreType storeType = StoreType.BRANCH;

    @NotNull(message = "Zone is required")
    private UUID zoneId;

    // Address
    @NotBlank(message = "Address line 1 is required")
    private String addressLine1;
    private String addressLine2;

    @NotBlank(message = "City is required")
    private String city;
    private String state;
    private String country = "SA";
    private String postalCode;

    @DecimalMin("-90.0")  @DecimalMax("90.0")
    private BigDecimal latitude;
    @DecimalMin("-180.0") @DecimalMax("180.0")
    private BigDecimal longitude;

    // Contact
    private String primaryContactName;
    @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$", message = "Invalid phone number")
    private String contactPhone;
    @Email
    private String contactEmail;

    // Operations
    private LocalTime openingTime;
    private LocalTime closingTime;
    private String[] workingDays;

    @Min(1) @Max(120)
    private Integer avgPrepTimeMinutes = 15;

    @Min(1) @Max(5000)
    private Integer maxDailyOrders = 200;
}
