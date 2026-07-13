package com.dms.dispatch.entity;

import com.dms.dispatch.enums.OfferStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "dispatch_offers")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DispatchOffer {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id", nullable = false)
    private DispatchAttempt attempt;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "driver_id", nullable = false)
    private UUID driverId;

    @Column(name = "driver_code", length = 50)
    private String driverCode;

    @Column(name = "vendor_id")
    private UUID vendorId;

    @Column(name = "offer_round", nullable = false)
    @Builder.Default
    private Integer offerRound = 1;

    @Column(name = "driver_score", precision = 6, scale = 4)
    private BigDecimal driverScore;

    @Column(name = "distance_km", precision = 8, scale = 3)
    private BigDecimal distanceKm;

    @Column(name = "eta_minutes")
    private Integer etaMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private OfferStatus status = OfferStatus.SENT;

    @Column(name = "sent_at", updatable = false)
    private LocalDateTime sentAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "rejection_reason", length = 200)
    private String rejectionReason;

    @PrePersist
    protected void onCreate() { if (sentAt == null) sentAt = LocalDateTime.now(); }
}
