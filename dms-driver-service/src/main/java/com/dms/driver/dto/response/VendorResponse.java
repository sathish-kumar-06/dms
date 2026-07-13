package com.dms.driver.dto.response;

import com.dms.driver.entity.Vendor;
import com.dms.driver.enums.VendorStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Data @Builder
public class VendorResponse {
    private UUID id;
    private String vendorCode;
    private String vendorName;
    private String vendorNameAr;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private LocalDate contractStartDate;
    private LocalDate contractEndDate;
    private BigDecimal baseRatePerKm;
    private BigDecimal baseRatePerOrder;
    private String currency;
    private VendorStatus status;
    private Integer driverCount;
    private LocalDateTime createdAt;

    public static VendorResponse from(Vendor v) {
        return VendorResponse.builder()
                .id(v.getId())
                .vendorCode(v.getVendorCode())
                .vendorName(v.getVendorName())
                .vendorNameAr(v.getVendorNameAr())
                .contactName(v.getContactName())
                .contactPhone(v.getContactPhone())
                .contactEmail(v.getContactEmail())
                .contractStartDate(v.getContractStartDate())
                .contractEndDate(v.getContractEndDate())
                .baseRatePerKm(v.getBaseRatePerKm())
                .baseRatePerOrder(v.getBaseRatePerOrder())
                .currency(v.getCurrency())
                .status(v.getStatus())
                .driverCount(v.getDrivers() != null ? v.getDrivers().size() : 0)
                .createdAt(v.getCreatedAt())
                .build();
    }
}
