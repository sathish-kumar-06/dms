package com.dms.finance.entity;

import com.dms.finance.enums.PayoutStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "payouts")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Payout {
    @Id @UuidGenerator @Column(updatable = false, nullable = false) private UUID id;
    @Column(name = "payout_number", nullable = false, unique = true, length = 50) private String payoutNumber;
    @Column(name = "party_type", nullable = false, length = 20) private String partyType;
    @Column(name = "party_id", nullable = false) private UUID partyId;
    @Column(name = "period_from", nullable = false) private LocalDate periodFrom;
    @Column(name = "period_to", nullable = false) private LocalDate periodTo;
    @Column(name = "order_count", nullable = false) @Builder.Default private Integer orderCount = 0;
    @Column(name = "gross_amount", nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal grossAmount = BigDecimal.ZERO;
    @Column(name = "deductions", nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal deductions = BigDecimal.ZERO;
    @Column(name = "net_amount", nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal netAmount = BigDecimal.ZERO;
    @Column(nullable = false, length = 3) @Builder.Default private String currency = "SAR";
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) @Builder.Default private PayoutStatus status = PayoutStatus.PENDING;
    @Column(name = "payment_method", length = 30) private String paymentMethod;
    @Column(name = "payment_ref", length = 200) private String paymentRef;
    @Column(name = "approved_by") private UUID approvedBy;
    @Column(name = "approved_at") private LocalDateTime approvedAt;
    @Column(name = "paid_at") private LocalDateTime paidAt;
    @Column(columnDefinition = "TEXT") private String notes;
    @Column(name = "created_at", updatable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at") private LocalDateTime updatedAt;
    @PrePersist protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = LocalDateTime.now(); }
    @PreUpdate  protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
