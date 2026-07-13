package com.dms.finance.kafka.producer;

import com.dms.finance.entity.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class FinanceEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.finance-events}")
    private String financeEventsTopic;

    public void publishCodCollected(OrderFinancial f) {
        Map<String, Object> e = base("dms.finance.cod.collected");
        e.put("orderId",      f.getOrderId().toString());
        e.put("trackingCode", f.getTrackingCode());
        e.put("driverId",     f.getDriverId() != null ? f.getDriverId().toString() : null);
        e.put("codAmount",    f.getCodAmount());
        e.put("codCollected", f.getCodCollected());
        e.put("codStatus",    f.getCodStatus().name());
        send(f.getOrderId().toString(), e);
    }

    public void publishPayoutGenerated(Payout payout) {
        Map<String, Object> e = base("dms.finance.payout.generated");
        e.put("payoutId",     payout.getId().toString());
        e.put("payoutNumber", payout.getPayoutNumber());
        e.put("partyType",    payout.getPartyType());
        e.put("partyId",      payout.getPartyId().toString());
        e.put("netAmount",    payout.getNetAmount());
        e.put("orderCount",   payout.getOrderCount());
        send(payout.getPartyId().toString(), e);
    }

    public void publishReconciliationCompleted(ReconciliationBatch batch) {
        Map<String, Object> e = base("dms.finance.reconciliation.completed");
        e.put("batchId",           batch.getId().toString());
        e.put("batchNumber",       batch.getBatchNumber());
        e.put("status",            batch.getStatus());
        e.put("totalOrders",       batch.getTotalOrders());
        e.put("totalCodVariance",  batch.getTotalCodVariance());
        e.put("totalDmsRevenue",   batch.getTotalDmsRevenue());
        send("reconciliation", e);
    }

    private Map<String, Object> base(String type) {
        Map<String, Object> e = new HashMap<>();
        e.put("eventId", UUID.randomUUID().toString());
        e.put("eventType", type);
        e.put("source", "finance-service");
        e.put("occurredAt", LocalDateTime.now().toString());
        return e;
    }

    private void send(String key, Map<String, Object> event) {
        kafkaTemplate.send(financeEventsTopic, key, event).whenComplete((r, ex) -> {
            if (ex != null) log.error("Failed to publish finance event: {}", ex.getMessage());
        });
    }
}
