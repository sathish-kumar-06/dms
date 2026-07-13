package com.dms.finance.entity;

import com.dms.finance.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LedgerEntry {
    @Id @UuidGenerator @Column(updatable = false, nullable = false) private UUID id;
    @Column(name = "order_id") private UUID orderId;
    @Column(name = "tracking_code", length = 50) private String trackingCode;
    @Enumerated(EnumType.STRING) @Column(name = "entry_type", nullable = false, length = 30) private LedgerEntryType entryType;
    @Column(name = "account_type", nullable = false, length = 30) private String accountType;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 6) private LedgerDirection direction;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal amount;
    @Column(nullable = false, length = 3) @Builder.Default private String currency = "SAR";
    @Column(name = "party_type", length = 20) private String partyType;
    @Column(name = "party_id") private UUID partyId;
    @Column(name = "payout_id") private UUID payoutId;
    @Column(name = "invoice_id") private UUID invoiceId;
    @Column(name = "reconciliation_batch_id") private UUID reconciliationBatchId;
    @Column(columnDefinition = "TEXT") private String description;
    @Column(name = "occurred_at", updatable = false) private LocalDateTime occurredAt;
    @PrePersist protected void onCreate() { if (occurredAt == null) occurredAt = LocalDateTime.now(); }
}
