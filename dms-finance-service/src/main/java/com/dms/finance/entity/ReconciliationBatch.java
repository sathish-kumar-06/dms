package com.dms.finance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_batches")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ReconciliationBatch {
    @Id @UuidGenerator @Column(updatable = false, nullable = false) private UUID id;
    @Column(name = "batch_number", nullable = false, unique = true, length = 50) private String batchNumber;
    @Column(name = "period_from", nullable = false) private LocalDate periodFrom;
    @Column(name = "period_to", nullable = false) private LocalDate periodTo;
    @Column(name = "total_orders", nullable = false) @Builder.Default private Integer totalOrders = 0;
    @Column(name = "total_cod_expected",  nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal totalCodExpected  = BigDecimal.ZERO;
    @Column(name = "total_cod_collected", nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal totalCodCollected = BigDecimal.ZERO;
    @Column(name = "total_cod_variance",  nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal totalCodVariance  = BigDecimal.ZERO;
    @Column(name = "total_dms_revenue",   nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal totalDmsRevenue   = BigDecimal.ZERO;
    @Column(name = "total_driver_payout", nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal totalDriverPayout = BigDecimal.ZERO;
    @Column(nullable = false, length = 30) @Builder.Default private String status = "RUNNING";
    @Column(name = "run_at", updatable = false) private LocalDateTime runAt;
    @Column(name = "completed_at") private LocalDateTime completedAt;
    @Column(columnDefinition = "TEXT") private String notes;
    @PrePersist protected void onCreate() { if (runAt == null) runAt = LocalDateTime.now(); }
}
