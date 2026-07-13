package com.dms.dispatch.entity;

import com.dms.dispatch.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "dispatch_requests")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DispatchRequest {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    // ── Order context ─────────────────────────────────────
    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "order_tracking_code", nullable = false, length = 50)
    private String orderTrackingCode;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "store_code", nullable = false, length = 50)
    private String storeCode;

    @Column(length = 100)
    private String city;

    // ── Order characteristics ─────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false, length = 20)
    @Builder.Default
    private OrderType orderType = OrderType.STANDARD;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Priority priority = Priority.NORMAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "dispatch_method", nullable = false, length = 20)
    @Builder.Default
    private DispatchMethod dispatchMethod = DispatchMethod.AUTO;

    @Column(name = "is_fragile", nullable = false)
    @Builder.Default
    private Boolean isFragile = false;

    @Column(name = "requires_refrigeration", nullable = false)
    @Builder.Default
    private Boolean requiresRefrigeration = false;

    @Column(name = "package_weight_kg", precision = 8, scale = 3)
    private BigDecimal packageWeightKg;

    @Column(name = "delivery_latitude", precision = 10, scale = 8)
    private BigDecimal deliveryLatitude;

    @Column(name = "delivery_longitude", precision = 11, scale = 8)
    private BigDecimal deliveryLongitude;

    // ── Assignment ────────────────────────────────────────
    @Column(name = "assigned_driver_id")
    private UUID assignedDriverId;

    @Column(name = "assigned_driver_code", length = 50)
    private String assignedDriverCode;

    @Column(name = "assigned_vendor_id")
    private UUID assignedVendorId;

    @Column(name = "assigned_vehicle_id")
    private UUID assignedVehicleId;

    // ── Status ────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private DispatchStatus status = DispatchStatus.PENDING;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 3;

    @Column(name = "failure_reason", length = 300)
    private String failureReason;

    // ── Timing ────────────────────────────────────────────
    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Column(name = "dispatched_at")
    private LocalDateTime dispatchedAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "timeout_at")
    private LocalDateTime timeoutAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "dispatchRequest", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("offeredAt ASC")
    @Builder.Default
    private List<DispatchOffer> offers = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (requestedAt == null) requestedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }

    public boolean isTerminal() {
        return status == DispatchStatus.ACCEPTED
            || status == DispatchStatus.FAILED
            || status == DispatchStatus.CANCELLED
            || status == DispatchStatus.COMPLETED;
    }

    public boolean hasAttemptsLeft() {
        return attemptCount < maxAttempts;
    }
}
