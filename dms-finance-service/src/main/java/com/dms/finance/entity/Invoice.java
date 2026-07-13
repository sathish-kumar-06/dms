package com.dms.finance.entity;

import com.dms.finance.enums.InvoiceStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "invoices")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Invoice {
    @Id @UuidGenerator @Column(updatable = false, nullable = false) private UUID id;
    @Column(name = "invoice_number", nullable = false, unique = true, length = 50) private String invoiceNumber;
    @Column(name = "store_id", nullable = false) private UUID storeId;
    @Column(name = "store_code", length = 50) private String storeCode;
    @Column(name = "period_from", nullable = false) private LocalDate periodFrom;
    @Column(name = "period_to", nullable = false) private LocalDate periodTo;
    @Column(name = "order_count", nullable = false) @Builder.Default private Integer orderCount = 0;
    @Column(nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal subtotal = BigDecimal.ZERO;
    @Column(name = "vat_amount", nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal vatAmount = BigDecimal.ZERO;
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2) @Builder.Default private BigDecimal totalAmount = BigDecimal.ZERO;
    @Column(nullable = false, length = 3) @Builder.Default private String currency = "SAR";
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) @Builder.Default private InvoiceStatus status = InvoiceStatus.DRAFT;
    @Column(name = "due_date") private LocalDate dueDate;
    @Column(name = "paid_at") private LocalDateTime paidAt;
    @Column(name = "payment_ref", length = 200) private String paymentRef;
    @Column(columnDefinition = "TEXT") private String notes;
    @Column(name = "created_at", updatable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at") private LocalDateTime updatedAt;
    @PrePersist protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = LocalDateTime.now(); }
    @PreUpdate  protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
