package com.dms.driver.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreateVendorRequest {

    @NotBlank
    @Pattern(regexp = "^[A-Z0-9\\-]{3,20}$")
    private String vendorCode;

    @NotBlank
    private String vendorName;

    private String vendorNameAr;
    private String contactName;

    @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$")
    private String contactPhone;

    @Email
    private String contactEmail;

    private LocalDate contractStartDate;
    private LocalDate contractEndDate;
    private BigDecimal baseRatePerKm;
    private BigDecimal baseRatePerOrder;
}
