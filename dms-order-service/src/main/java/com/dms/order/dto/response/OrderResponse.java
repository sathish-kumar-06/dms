package com.dms.order.dto.response;

import com.dms.order.entity.DeliveryOrder;
import com.dms.order.entity.OrderItem;
import com.dms.order.enums.*;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import com.dms.order.entity.StatusTransitionValidator;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderResponse {

    private UUID id;
    private String omsOrderId;
    private String omsOrderRef;
    private String trackingCode;
    private String trackingUrl;

    // Store
    private UUID storeId;
    private String storeCode;

    // Invoice
    private String invoiceNumber;
    private LocalDate invoiceDate;
    private BigDecimal invoiceAmount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String currency;
    private String invoicePdfUrl;

    // Customer
    private String customerName;
    private String customerPhone;
    private String customerPhoneAlt;
    private String customerEmail;

    // Address
    private String deliveryAddressLine1;
    private String deliveryAddressLine2;
    private String deliveryCity;
    private String deliveryState;
    private String deliveryCountry;
    private String deliveryPostalCode;
    private BigDecimal deliveryLatitude;
    private BigDecimal deliveryLongitude;
    private String deliveryAddressNotes;

    // Classification
    private OrderType orderType;
    private Priority priority;
    private PaymentType paymentType;
    private BigDecimal codAmount;
    private String specialInstructions;

    // Package
    private String packageType;
    private BigDecimal packageWeightKg;
    private Integer packageCount;
    private Boolean isFragile;
    private Boolean requiresRefrigeration;

    // Driver
    private UUID driverId;
    private String driverType;
    private UUID vendorId;

    // Scheduling
    private LocalDateTime scheduledDeliveryAt;
    private LocalDateTime deliveryWindowStart;
    private LocalDateTime deliveryWindowEnd;
    private LocalDateTime estimatedDeliveryAt;
    private LocalDateTime actualPickupAt;
    private LocalDateTime actualDeliveryAt;
    private Integer slaHours;
    private LocalDateTime slaBreachAt;
    private Boolean isSlaBreached;

    // Status
    private OrderStatus status;
    private OrderStatus previousStatus;
    private Set<OrderStatus> allowedNextStatuses;
    private String failureReason;
    private Integer retryCount;
    private Integer maxRetries;

    // Items
    private List<OrderItemResponse> items;

    // Audit
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data @Builder
    public static class OrderItemResponse {
        private UUID id;
        private String omsItemId;
        private String sku;
        private String itemName;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalPrice;

        public static OrderItemResponse from(OrderItem item) {
            return OrderItemResponse.builder()
                    .id(item.getId())
                    .omsItemId(item.getOmsItemId())
                    .sku(item.getSku())
                    .itemName(item.getItemName())
                    .quantity(item.getQuantity())
                    .unitPrice(item.getUnitPrice())
                    .totalPrice(item.getTotalPrice())
                    .build();
        }
    }

    public static OrderResponse from(DeliveryOrder o) {
        return OrderResponse.builder()
                .id(o.getId())
                .omsOrderId(o.getOmsOrderId())
                .omsOrderRef(o.getOmsOrderRef())
                .trackingCode(o.getTrackingCode())
                .trackingUrl(o.getTrackingUrl())
                .storeId(o.getStoreId())
                .storeCode(o.getStoreCode())
                .invoiceNumber(o.getInvoiceNumber())
                .invoiceDate(o.getInvoiceDate())
                .invoiceAmount(o.getInvoiceAmount())
                .taxAmount(o.getTaxAmount())
                .totalAmount(o.getTotalAmount())
                .currency(o.getCurrency())
                .invoicePdfUrl(o.getInvoicePdfUrl())
                .customerName(o.getCustomerName())
                .customerPhone(o.getCustomerPhone())
                .customerPhoneAlt(o.getCustomerPhoneAlt())
                .customerEmail(o.getCustomerEmail())
                .deliveryAddressLine1(o.getDeliveryAddressLine1())
                .deliveryAddressLine2(o.getDeliveryAddressLine2())
                .deliveryCity(o.getDeliveryCity())
                .deliveryState(o.getDeliveryState())
                .deliveryCountry(o.getDeliveryCountry())
                .deliveryPostalCode(o.getDeliveryPostalCode())
                .deliveryLatitude(o.getDeliveryLatitude())
                .deliveryLongitude(o.getDeliveryLongitude())
                .deliveryAddressNotes(o.getDeliveryAddressNotes())
                .orderType(o.getOrderType())
                .priority(o.getPriority())
                .paymentType(o.getPaymentType())
                .codAmount(o.getCodAmount())
                .specialInstructions(o.getSpecialInstructions())
                .packageType(o.getPackageType())
                .packageWeightKg(o.getPackageWeightKg())
                .packageCount(o.getPackageCount())
                .isFragile(o.getIsFragile())
                .requiresRefrigeration(o.getRequiresRefrigeration())
                .driverId(o.getDriverId())
                .driverType(o.getDriverType())
                .vendorId(o.getVendorId())
                .scheduledDeliveryAt(o.getScheduledDeliveryAt())
                .deliveryWindowStart(o.getDeliveryWindowStart())
                .deliveryWindowEnd(o.getDeliveryWindowEnd())
                .estimatedDeliveryAt(o.getEstimatedDeliveryAt())
                .actualPickupAt(o.getActualPickupAt())
                .actualDeliveryAt(o.getActualDeliveryAt())
                .slaHours(o.getSlaHours())
                .slaBreachAt(o.getSlaBreachAt())
                .isSlaBreached(o.getIsSlaBreached())
                .status(o.getStatus())
                .previousStatus(o.getPreviousStatus())
                .allowedNextStatuses(StatusTransitionValidator.getAllowedTransitions(o.getStatus()))
                .failureReason(o.getFailureReason())
                .retryCount(o.getRetryCount())
                .maxRetries(o.getMaxRetries())
                .items(o.getItems() != null
                        ? o.getItems().stream().map(OrderItemResponse::from).collect(Collectors.toList())
                        : List.of())
                .createdAt(o.getCreatedAt())
                .updatedAt(o.getUpdatedAt())
                .build();
    }
}
