package com.dms.order.entity;

import com.dms.order.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "delivery_orders")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DeliveryOrder {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    // ── OMS References ────────────────────────────────────
    @Column(name = "oms_order_id", nullable = false, unique = true, length = 100)
    private String omsOrderId;

    @Column(name = "oms_order_ref", length = 100)
    private String omsOrderRef;

    @Column(name = "tracking_code", nullable = false, unique = true, length = 50)
    private String trackingCode;

    @Column(name = "tracking_url", length = 500)
    private String trackingUrl;

    // ── Store ─────────────────────────────────────────────
    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "store_code", nullable = false, length = 50)
    private String storeCode;

    // ── Invoice Snapshot ──────────────────────────────────
    @Column(name = "invoice_number", length = 100)
    private String invoiceNumber;

    @Column(name = "invoice_date")
    private LocalDate invoiceDate;

    @Column(name = "invoice_amount", precision = 12, scale = 2)
    private BigDecimal invoiceAmount;

    @Column(name = "tax_amount", precision = 12, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "total_amount", precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 5)
    @Builder.Default
    private String currency = "SAR";

    @Column(name = "invoice_pdf_url", length = 500)
    private String invoicePdfUrl;

    // ── Customer ──────────────────────────────────────────
    @Column(name = "customer_name", nullable = false, length = 200)
    private String customerName;

    @Column(name = "customer_phone", nullable = false, length = 30)
    private String customerPhone;

    @Column(name = "customer_phone_alt", length = 30)
    private String customerPhoneAlt;

    @Column(name = "customer_email", length = 150)
    private String customerEmail;

    // ── Delivery Address ──────────────────────────────────
    @Column(name = "delivery_address_line1", nullable = false, length = 300)
    private String deliveryAddressLine1;

    @Column(name = "delivery_address_line2", length = 300)
    private String deliveryAddressLine2;

    @Column(name = "delivery_city", nullable = false, length = 100)
    private String deliveryCity;

    @Column(name = "delivery_state", length = 100)
    private String deliveryState;

    @Column(name = "delivery_country", nullable = false, length = 10)
    @Builder.Default
    private String deliveryCountry = "SA";

    @Column(name = "delivery_postal_code", length = 20)
    private String deliveryPostalCode;

    @Column(name = "delivery_latitude", precision = 10, scale = 8)
    private BigDecimal deliveryLatitude;

    @Column(name = "delivery_longitude", precision = 11, scale = 8)
    private BigDecimal deliveryLongitude;

    @Column(name = "delivery_address_notes")
    private String deliveryAddressNotes;

    // ── Order Classification ──────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false, length = 20)
    @Builder.Default
    private OrderType orderType = OrderType.STANDARD;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Priority priority = Priority.NORMAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type", nullable = false, length = 20)
    @Builder.Default
    private PaymentType paymentType = PaymentType.PREPAID;

    @Column(name = "cod_amount", precision = 12, scale = 2)
    private BigDecimal codAmount;

    @Column(name = "special_instructions")
    private String specialInstructions;

    // ── Package ───────────────────────────────────────────
    @Column(name = "package_type", length = 30)
    private String packageType;

    @Column(name = "package_weight_kg", precision = 8, scale = 3)
    private BigDecimal packageWeightKg;

    @Column(name = "package_length_cm", precision = 8, scale = 2)
    private BigDecimal packageLengthCm;

    @Column(name = "package_width_cm", precision = 8, scale = 2)
    private BigDecimal packageWidthCm;

    @Column(name = "package_height_cm", precision = 8, scale = 2)
    private BigDecimal packageHeightCm;

    @Column(name = "package_count", nullable = false)
    @Builder.Default
    private Integer packageCount = 1;

    @Column(name = "is_fragile", nullable = false)
    @Builder.Default
    private Boolean isFragile = false;

    @Column(name = "requires_refrigeration", nullable = false)
    @Builder.Default
    private Boolean requiresRefrigeration = false;

    // ── Driver Assignment ─────────────────────────────────
    @Column(name = "driver_id")
    private UUID driverId;

    @Column(name = "driver_type", length = 20)
    private String driverType;

    @Column(name = "vendor_id")
    private UUID vendorId;

    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "dispatch_method", length = 20)
    @Builder.Default
    private DispatchMethod dispatchMethod = DispatchMethod.AUTO;

    // ── Scheduling & SLA ──────────────────────────────────
    @Column(name = "scheduled_delivery_at")
    private LocalDateTime scheduledDeliveryAt;

    @Column(name = "delivery_window_start")
    private LocalDateTime deliveryWindowStart;

    @Column(name = "delivery_window_end")
    private LocalDateTime deliveryWindowEnd;

    @Column(name = "estimated_delivery_at")
    private LocalDateTime estimatedDeliveryAt;

    @Column(name = "actual_pickup_at")
    private LocalDateTime actualPickupAt;

    @Column(name = "actual_delivery_at")
    private LocalDateTime actualDeliveryAt;

    @Column(name = "sla_hours", nullable = false)
    @Builder.Default
    private Integer slaHours = 24;

    @Column(name = "sla_breach_at")
    private LocalDateTime slaBreachAt;

    @Column(name = "is_sla_breached", nullable = false)
    @Builder.Default
    private Boolean isSlaBreached = false;

    // ── Status ────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private OrderStatus status = OrderStatus.OMS_RECEIVED;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private OrderStatus previousStatus;

    @Column(name = "failure_reason", length = 200)
    private String failureReason;

    @Column(name = "failure_notes")
    private String failureNotes;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 3;

    // ── Audit ─────────────────────────────────────────────
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    // ── Relationships ─────────────────────────────────────
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC")
    @Builder.Default
    private List<OrderStatusHistory> statusHistory = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public boolean canTransitionTo(OrderStatus newStatus) {
        if (status.isTerminal()) return false;
        return StatusTransitionValidator.isValid(status, newStatus);
    }

    public boolean isRetryable() {
        return status == OrderStatus.DELIVERY_FAILED && retryCount < maxRetries;
    }
}
