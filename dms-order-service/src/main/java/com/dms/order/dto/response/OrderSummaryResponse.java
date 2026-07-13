package com.dms.order.dto.response;

import com.dms.order.entity.DeliveryOrder;
import com.dms.order.entity.OrderStatusHistory;
import com.dms.order.enums.OrderStatus;
import com.dms.order.enums.OrderType;
import com.dms.order.enums.PaymentType;
import com.dms.order.enums.Priority;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder
public class OrderSummaryResponse {

    private UUID id;
    private String trackingCode;
    private String omsOrderId;
    private String storeCode;
    private String customerName;
    private String customerPhone;
    private String deliveryCity;
    private OrderStatus status;
    private OrderType orderType;
    private Priority priority;
    private PaymentType paymentType;
    private BigDecimal totalAmount;
    private String currency;
    private UUID driverId;
    private Boolean isSlaBreached;
    private LocalDateTime estimatedDeliveryAt;
    private LocalDateTime createdAt;

    public static OrderSummaryResponse from(DeliveryOrder o) {
        return OrderSummaryResponse.builder()
                .id(o.getId())
                .trackingCode(o.getTrackingCode())
                .omsOrderId(o.getOmsOrderId())
                .storeCode(o.getStoreCode())
                .customerName(o.getCustomerName())
                .customerPhone(o.getCustomerPhone())
                .deliveryCity(o.getDeliveryCity())
                .status(o.getStatus())
                .orderType(o.getOrderType())
                .priority(o.getPriority())
                .paymentType(o.getPaymentType())
                .totalAmount(o.getTotalAmount())
                .currency(o.getCurrency())
                .driverId(o.getDriverId())
                .isSlaBreached(o.getIsSlaBreached())
                .estimatedDeliveryAt(o.getEstimatedDeliveryAt())
                .createdAt(o.getCreatedAt())
                .build();
    }
}
