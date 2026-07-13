package com.dms.tracking.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "order_tracking_snapshots")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OrderTrackingSnapshot {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "tracking_code", nullable = false, unique = true, length = 50)
    private String trackingCode;

    // ── Order context ────────────────────────────────────────────
    @Column(name = "order_status", nullable = false, length = 30)
    private String orderStatus;

    @Column(name = "store_id")
    private UUID storeId;

    @Column(name = "store_lat", precision = 10, scale = 8)
    private BigDecimal storeLat;

    @Column(name = "store_lon", precision = 11, scale = 8)
    private BigDecimal storeLon;

    @Column(name = "dest_lat", precision = 10, scale = 8)
    private BigDecimal destLat;

    @Column(name = "dest_lon", precision = 11, scale = 8)
    private BigDecimal destLon;

    @Column(name = "dest_address", columnDefinition = "TEXT")
    private String destAddress;

    // ── Driver context ───────────────────────────────────────────
    @Column(name = "driver_id")
    private UUID driverId;

    @Column(name = "driver_name", length = 200)
    private String driverName;

    @Column(name = "driver_phone", length = 30)
    private String driverPhone;

    @Column(name = "driver_lat", precision = 10, scale = 8)
    private BigDecimal driverLat;

    @Column(name = "driver_lon", precision = 11, scale = 8)
    private BigDecimal driverLon;

    @Column(name = "driver_speed_kmh", precision = 6, scale = 2)
    private BigDecimal driverSpeedKmh;

    @Column(name = "driver_heading", precision = 5, scale = 2)
    private BigDecimal driverHeading;

    @Column(name = "driver_location_at")
    private LocalDateTime driverLocationAt;

    // ── ETA ──────────────────────────────────────────────────────
    @Column(name = "eta_minutes")
    private Integer etaMinutes;

    @Column(name = "eta_updated_at")
    private LocalDateTime etaUpdatedAt;

    @Column(name = "estimated_arrival")
    private LocalDateTime estimatedArrival;

    // ── Milestones ───────────────────────────────────────────────
    @Column(name = "picked_up_at")
    private LocalDateTime pickedUpAt;

    @Column(name = "in_transit_at")
    private LocalDateTime inTransitAt;

    @Column(name = "near_destination_at")
    private LocalDateTime nearDestinationAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    // ── Audit ────────────────────────────────────────────────────
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = LocalDateTime.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }

    public boolean isLocationStale(int staleThresholdSeconds) {
        if (driverLocationAt == null) return true;
        return driverLocationAt.isBefore(LocalDateTime.now().minusSeconds(staleThresholdSeconds));
    }

    public boolean isActive() {
        return orderStatus != null
            && !orderStatus.equals("DELIVERED")
            && !orderStatus.equals("CANCELLED")
            && !orderStatus.equals("RETURNED_TO_STORE");
    }
}
