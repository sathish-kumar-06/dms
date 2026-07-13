package com.dms.oms.entity;

import com.dms.oms.enums.MappingStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "oms_incoming_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OmsIncomingOrder {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "oms_order_id", nullable = false, unique = true, length = 100)
    private String omsOrderId;

    @Column(name = "oms_order_ref", length = 100)
    private String omsOrderRef;

    @Column(name = "store_code", nullable = false, length = 50)
    private String storeCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> rawPayload;

    @Enumerated(EnumType.STRING)
    @Column(name = "mapping_status", nullable = false, length = 30)
    @Builder.Default
    private MappingStatus mappingStatus = MappingStatus.PENDING;

    @Column(name = "dms_order_id")
    private UUID dmsOrderId;

    @Column(name = "mapping_error", columnDefinition = "TEXT")
    private String mappingError;

    @Column(name = "oms_source_ip", length = 45)
    private String omsSourceIp;

    @Column(name = "api_version", length = 10)
    private String apiVersion;

    @Column(name = "received_at", nullable = false, updatable = false)
    private LocalDateTime receivedAt;

    @Column(name = "mapped_at")
    private LocalDateTime mappedAt;

    @PrePersist
    protected void onCreate() {
        receivedAt = LocalDateTime.now();
    }
}
