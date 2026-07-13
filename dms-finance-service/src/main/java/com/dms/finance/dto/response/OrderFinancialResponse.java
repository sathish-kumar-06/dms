package com.dms.finance.dto.response;

import com.dms.finance.entity.OrderFinancial;
import com.dms.finance.enums.CodStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder @JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderFinancialResponse {
    private UUID id;
    private UUID orderId;
    private String trackingCode;
    private String storeCode;
    private UUID driverId;
    private String driverType;
    private UUID vendorId;
    private BigDecimal orderValue;
    private BigDecimal deliveryFee;
    private BigDecimal deliveryFeeVat;
    private BigDecimal codAmount;
    private BigDecimal codCollected;
    private BigDecimal codVariance;
    private BigDecimal driverCommission;
    private BigDecimal dmsRevenue;
    private String currency;
    private String paymentMethod;
    private CodStatus codStatus;
    private LocalDateTime codCollectedAt;
    private Boolean reconciled;
    private Boolean driverPaidOut;
    private UUID driverPayoutId;
    private Boolean storeInvoiced;
    private UUID storeInvoiceId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static OrderFinancialResponse from(OrderFinancial f) {
        return OrderFinancialResponse.builder()
                .id(f.getId()).orderId(f.getOrderId()).trackingCode(f.getTrackingCode())
                .storeCode(f.getStoreCode()).driverId(f.getDriverId()).driverType(f.getDriverType())
                .vendorId(f.getVendorId()).orderValue(f.getOrderValue()).deliveryFee(f.getDeliveryFee())
                .deliveryFeeVat(f.getDeliveryFeeVat()).codAmount(f.getCodAmount())
                .codCollected(f.getCodCollected()).codVariance(f.getCodVariance())
                .driverCommission(f.getDriverCommission()).dmsRevenue(f.getDmsRevenue())
                .currency(f.getCurrency()).paymentMethod(f.getPaymentMethod()).codStatus(f.getCodStatus())
                .codCollectedAt(f.getCodCollectedAt()).reconciled(f.getReconciled())
                .driverPaidOut(f.getDriverPaidOut()).driverPayoutId(f.getDriverPayoutId())
                .storeInvoiced(f.getStoreInvoiced()).storeInvoiceId(f.getStoreInvoiceId())
                .createdAt(f.getCreatedAt()).updatedAt(f.getUpdatedAt())
                .build();
    }
}
