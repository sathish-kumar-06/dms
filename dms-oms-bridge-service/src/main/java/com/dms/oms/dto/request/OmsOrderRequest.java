package com.dms.oms.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class OmsOrderRequest {

    @NotBlank(message = "OMS order ID is required")
    private String omsOrderId;

    private String omsOrderRef;

    @NotBlank(message = "Store code is required")
    private String storeCode;

    @Valid
    @NotNull(message = "Invoice details are required")
    private InvoiceDto invoice;

    @Valid
    @NotNull(message = "Customer details are required")
    private CustomerDto customer;

    @Valid
    @NotNull(message = "Delivery address is required")
    private DeliveryAddressDto deliveryAddress;

    @Valid
    @NotNull(message = "Order details are required")
    private OrderDetailsDto orderDetails;

    @Valid
    @NotNull(message = "Package info is required")
    private PackageDto packageInfo;

    @Valid
    private List<OrderItemDto> items;

    // ── Nested DTOs ───────────────────────────────────────

    @Data
    public static class InvoiceDto {
        @NotBlank private String invoiceNumber;
        private String invoiceDate;
        private BigDecimal invoiceAmount;
        private BigDecimal taxAmount;
        private BigDecimal totalAmount;
        @NotBlank private String currency;
        private String invoicePdfUrl;
    }

    @Data
    public static class CustomerDto {
        @NotBlank private String name;
        @NotBlank @Pattern(regexp = "^\\+?[1-9]\\d{7,14}$") private String phone;
        private String phoneAlt;
        @Email private String email;
    }

    @Data
    public static class DeliveryAddressDto {
        @NotBlank private String line1;
        private String line2;
        @NotBlank private String city;
        private String state;
        @NotBlank private String country;
        private String postalCode;
        private Double latitude;
        private Double longitude;
        private String notes;
    }

    @Data
    public static class OrderDetailsDto {
        @NotBlank private String orderType;     // STANDARD, EXPRESS, SCHEDULED, SAME_DAY
        private String priority;                // LOW, NORMAL, HIGH, CRITICAL
        @NotBlank private String paymentType;   // PREPAID, COD, ONLINE
        private BigDecimal codAmount;
        private LocalDateTime scheduledDeliveryAt;
        private LocalDateTime deliveryWindowStart;
        private LocalDateTime deliveryWindowEnd;
        private String specialInstructions;
    }

    @Data
    public static class PackageDto {
        private String type;                    // PARCEL, ENVELOPE, FRAGILE, PERISHABLE
        private Double weightKg;
        private Double lengthCm;
        private Double widthCm;
        private Double heightCm;
        private Integer count;
        private Boolean isFragile;
        private Boolean requiresRefrigeration;
    }

    @Data
    public static class OrderItemDto {
        private String omsItemId;
        private String sku;
        @NotBlank private String itemName;
        @Min(1) private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalPrice;
        private Double weightKg;
    }
}
