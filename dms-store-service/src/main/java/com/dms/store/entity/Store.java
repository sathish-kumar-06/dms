package com.dms.store.entity;

import com.dms.store.enums.StoreStatus;
import com.dms.store.enums.StoreType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Entity
@Table(name = "stores")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Store {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "store_code", nullable = false, unique = true, length = 50)
    private String storeCode;

    @Column(name = "store_name", nullable = false, length = 200)
    private String storeName;

    @Column(name = "store_name_ar", length = 200)
    private String storeNameAr;

    @Enumerated(EnumType.STRING)
    @Column(name = "store_type", nullable = false, length = 50)
    @Builder.Default
    private StoreType storeType = StoreType.BRANCH;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private StoreStatus status = StoreStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "zone_id", nullable = false)
    private Zone zone;

    // ── Address ───────────────────────────────────────────

    @Column(name = "address_line1", nullable = false, length = 255)
    private String addressLine1;

    @Column(name = "address_line2", length = 255)
    private String addressLine2;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String country = "SA";

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(precision = 10, scale = 8)
    private BigDecimal latitude;

    @Column(precision = 11, scale = 8)
    private BigDecimal longitude;

    // ── Contact ───────────────────────────────────────────

    @Column(name = "primary_contact_name", length = 150)
    private String primaryContactName;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "contact_email", length = 150)
    private String contactEmail;

    // ── Operations ────────────────────────────────────────

    @Column(name = "opening_time")
    private LocalTime openingTime;

    @Column(name = "closing_time")
    private LocalTime closingTime;

    @Column(name = "working_days", columnDefinition = "varchar(10)[]")
    private String[] workingDays;

    @Column(name = "avg_prep_time_minutes", nullable = false)
    @Builder.Default
    private Integer avgPrepTimeMinutes = 15;

    @Column(name = "max_daily_orders", nullable = false)
    @Builder.Default
    private Integer maxDailyOrders = 200;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "store", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @Builder.Default
    private List<StoreUser> storeUsers = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
