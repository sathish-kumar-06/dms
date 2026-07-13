package com.dms.dispatch.entity;

import com.dms.dispatch.enums.DispatchMethod;
import com.dms.dispatch.enums.DispatchStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(name = "dispatch_attempts")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DispatchAttempt {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    // ── Order context (logical ref — no FK to order-service) ────
    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "tracking_code", nullable = false, length = 50)
    private String trackingCode;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "store_code", length = 50)
    private String storeCode;

    @Column(length = 100)
    private String city;

    @Column(name = "order_type", length = 20)
    private String orderType;

    @Column(length = 20)
    private String priority;

    @Column(name = "requires_refrigeration", nullable = false)
    @Builder.Default
    private Boolean requiresRefrigeration = false;

    @Column(name = "package_weight_kg", precision = 8, scale = 2)
    private BigDecimal packageWeightKg;

    // ── Dispatch config ──────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "dispatch_method", nullable = false, length = 20)
    @Builder.Default
    private DispatchMethod dispatchMethod = DispatchMethod.AUTO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private DispatchStatus status = DispatchStatus.PENDING;

    // ── Assignment outcome ───────────────────────────────────────
    @Column(name = "assigned_driver_id")
    private UUID assignedDriverId;

    @Column(name = "assigned_vehicle_id")
    private UUID assignedVehicleId;

    @Column(name = "assigned_vendor_id")
    private UUID assignedVendorId;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    // ── Progress tracking ────────────────────────────────────────
    @Column(name = "attempt_number", nullable = false)
    @Builder.Default
    private Integer attemptNumber = 1;

    @Column(name = "total_offers_sent", nullable = false)
    @Builder.Default
    private Integer totalOffersSent = 0;

    @Column(name = "rounds_completed", nullable = false)
    @Builder.Default
    private Integer roundsCompleted = 0;

    @Column(name = "failure_reason", length = 300)
    private String failureReason;

    @Column(name = "broadcast_expires_at")
    private LocalDateTime broadcastExpiresAt;

    // ── Audit ────────────────────────────────────────────────────
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<DispatchOffer> offers = new ArrayList<>();

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = LocalDateTime.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
