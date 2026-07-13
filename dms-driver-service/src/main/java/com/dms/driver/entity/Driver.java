package com.dms.driver.entity;

import com.dms.driver.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "drivers")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Driver {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id", unique = true)
    private UUID userId;           // auth-service link — own drivers only

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_id")
    private Vendor vendor;         // null = own driver

    @Column(name = "driver_code", nullable = false, unique = true, length = 50)
    private String driverCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "driver_type", nullable = false, length = 20)
    @Builder.Default
    private DriverType driverType = DriverType.OWN_DRIVER;

    // ── Personal ──────────────────────────────────────────
    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(name = "full_name_ar", length = 200)
    private String fullNameAr;

    @Column(nullable = false, unique = true, length = 30)
    private String phone;

    @Column(name = "phone_alt", length = 30)
    private String phoneAlt;

    @Column(length = 150)
    private String email;

    @Column(name = "national_id", length = 50)
    private String nationalId;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "profile_photo_url", length = 500)
    private String profilePhotoUrl;

    // ── License & Docs ────────────────────────────────────
    @Column(name = "license_number", length = 50)
    private String licenseNumber;

    @Column(name = "license_expiry")
    private LocalDate licenseExpiry;

    @Column(name = "license_type", length = 20)
    private String licenseType;

    @Column(name = "iqama_number", length = 50)
    private String iqamaNumber;

    @Column(name = "iqama_expiry")
    private LocalDate iqamaExpiry;

    // ── Assignment ────────────────────────────────────────
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_vehicle_id")
    private Vehicle defaultVehicle;

    @Column(name = "default_zone_id")
    private UUID defaultZoneId;

    @Column(length = 100)
    private String city;

    // ── Availability ──────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "availability_status", nullable = false, length = 20)
    @Builder.Default
    private AvailabilityStatus availabilityStatus = AvailabilityStatus.OFFLINE;

    @Enumerated(EnumType.STRING)
    @Column(name = "driver_status", nullable = false, length = 20)
    @Builder.Default
    private DriverStatus driverStatus = DriverStatus.ACTIVE;

    @Column(name = "current_order_id")
    private UUID currentOrderId;

    @Column(name = "active_order_count", nullable = false)
    @Builder.Default
    private Integer activeOrderCount = 0;

    @Column(name = "max_concurrent_orders", nullable = false)
    @Builder.Default
    private Integer maxConcurrentOrders = 1;

    // ── Performance ───────────────────────────────────────
    @Column(name = "total_deliveries", nullable = false)
    @Builder.Default
    private Integer totalDeliveries = 0;

    @Column(name = "successful_deliveries", nullable = false)
    @Builder.Default
    private Integer successfulDeliveries = 0;

    @Column(name = "failed_deliveries", nullable = false)
    @Builder.Default
    private Integer failedDeliveries = 0;

    @Column(name = "avg_rating", precision = 3, scale = 2)
    @Builder.Default
    private BigDecimal avgRating = BigDecimal.ZERO;

    @Column(name = "rating_count", nullable = false)
    @Builder.Default
    private Integer ratingCount = 0;

    // ── Shift ─────────────────────────────────────────────
    @Column(name = "shift_start_at")
    private LocalDateTime shiftStartAt;

    @Column(name = "shift_end_at")
    private LocalDateTime shiftEndAt;

    @Column(name = "last_active_at")
    private LocalDateTime lastActiveAt;

    // ── Audit ─────────────────────────────────────────────
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @OneToMany(mappedBy = "driver", fetch = FetchType.LAZY)
    @Builder.Default
    private List<DriverDocument> documents = new ArrayList<>();

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = LocalDateTime.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }

    public boolean isAvailable() {
        return driverStatus == DriverStatus.ACTIVE
            && availabilityStatus == AvailabilityStatus.ONLINE
            && activeOrderCount < maxConcurrentOrders;
    }

    public double getSuccessRate() {
        if (totalDeliveries == 0) return 0.0;
        return (double) successfulDeliveries / totalDeliveries * 100.0;
    }
}
