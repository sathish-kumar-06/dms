package com.dms.finance.entity;

import com.dms.finance.enums.CodStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "order_financials")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OrderFinancial {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "order_id", nullable = false, unique = true)
    private UUID orderId;

    @Column(name = "tracking_code", nullable = false, length = 50)
    private String trackingCode;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "store_code", length = 50)
    private String storeCode;

    @Column(name = "driver_id")
    private UUID driverId;

    @Column(name = "driver_type", length = 20)
    private String driverType;

    @Column(name = "vendor_id")
    private UUID vendorId;

    // ── Amounts ──────────────────────────────────────────────────
    @Column(name = "order_value", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal orderValue = BigDecimal.ZERO;

    @Column(name = "delivery_fee", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal deliveryFee = BigDecimal.ZERO;

    @Column(name = "delivery_fee_vat", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal deliveryFeeVat = BigDecimal.ZERO;

    @Column(name = "cod_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal codAmount = BigDecimal.ZERO;

    @Column(name = "cod_collected", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal codCollected = BigDecimal.ZERO;

    @Column(name = "driver_commission", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal driverCommission = BigDecimal.ZERO;

    @Column(name = "dms_revenue", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal dmsRevenue = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    @Builder.Default
    private String currency = "SAR";

    @Column(name = "payment_method", nullable = false, length = 30)
    @Builder.Default
    private String paymentMethod = "CASH";

    // ── COD ──────────────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(name = "cod_status", nullable = false, length = 30)
    @Builder.Default
    private CodStatus codStatus = CodStatus.PENDING;

    @Column(name = "cod_collected_at")
    private LocalDateTime codCollectedAt;

    // ── Reconciliation ───────────────────────────────────────────
    @Column(nullable = false)
    @Builder.Default
    private Boolean reconciled = false;

    @Column(name = "reconciled_at")
    private LocalDateTime reconciledAt;

    @Column(name = "reconciliation_batch_id")
    private UUID reconciliationBatchId;

    // ── Payout ───────────────────────────────────────────────────
    @Column(name = "driver_paid_out", nullable = false)
    @Builder.Default
    private Boolean driverPaidOut = false;

    @Column(name = "driver_payout_id")
    private UUID driverPayoutId;

    @Column(name = "store_invoiced", nullable = false)
    @Builder.Default
    private Boolean storeInvoiced = false;

    @Column(name = "store_invoice_id")
    private UUID storeInvoiceId;

    // ── Audit ────────────────────────────────────────────────────
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = LocalDateTime.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }

    public BigDecimal getCodVariance() {
        return codCollected.subtract(codAmount);
    }
}
