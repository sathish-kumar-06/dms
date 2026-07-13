package com.dms.oms.service;

import com.dms.oms.dto.request.OmsOrderCancelRequest;
import com.dms.oms.dto.request.OmsOrderRequest;
import com.dms.oms.dto.response.OmsAckResponse;
import com.dms.oms.entity.OmsIncomingOrder;
import com.dms.oms.enums.MappingStatus;
import com.dms.oms.exception.DuplicateOrderException;
import com.dms.oms.exception.OrderNotFoundException;
import com.dms.oms.kafka.producer.OmsEventProducer;
import com.dms.oms.repository.OmsIncomingOrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OmsInboundServiceImpl implements OmsInboundService {

    private final OmsIncomingOrderRepository incomingOrderRepository;
    private final OmsEventProducer eventProducer;
    private final ObjectMapper objectMapper;

    // ── Receive Order ─────────────────────────────────────────────

    @Override
    @Transactional
    public OmsAckResponse receiveOrder(OmsOrderRequest request, String sourceIp) {

        // ① Idempotency check — deduplicate by omsOrderId
        if (incomingOrderRepository.existsByOmsOrderId(request.getOmsOrderId())) {
            log.warn("Duplicate order received: omsOrderId={}", request.getOmsOrderId());

            // Return previously assigned dmsOrderId so OMS stays in sync
            OmsIncomingOrder existing = incomingOrderRepository
                    .findByOmsOrderId(request.getOmsOrderId()).orElseThrow();

            return OmsAckResponse.builder()
                    .omsOrderId(request.getOmsOrderId())
                    .dmsOrderId(existing.getDmsOrderId() != null
                            ? existing.getDmsOrderId().toString() : null)
                    .status("DUPLICATE")
                    .message("Order already received — no duplicate created")
                    .receivedAt(existing.getReceivedAt())
                    .build();
        }

        // ② Persist raw payload immediately — never lose an order from OMS
        @SuppressWarnings("unchecked")
        Map<String, Object> rawPayload = objectMapper.convertValue(request, Map.class);

        OmsIncomingOrder record = OmsIncomingOrder.builder()
                .omsOrderId(request.getOmsOrderId())
                .omsOrderRef(request.getOmsOrderRef())
                .storeCode(request.getStoreCode())
                .rawPayload(rawPayload)
                .mappingStatus(MappingStatus.PENDING)
                .omsSourceIp(sourceIp)
                .apiVersion("v1")
                .build();

        record = incomingOrderRepository.save(record);

        // ③ Generate a DMS tracking code immediately
        String trackingCode = generateTrackingCode(request.getStoreCode());

        // ④ Publish to Kafka — Order Service will consume and create the delivery order
        try {
            eventProducer.publishOrderReceived(request, record.getId());

            // Mark as mapped (Order Service will update with its own UUID via callback)
            incomingOrderRepository.markAsMapped(record.getId(), record.getId(), MappingStatus.MAPPED);

            log.info("Order received and published: omsOrderId={}, trackingCode={}",
                    request.getOmsOrderId(), trackingCode);

        } catch (Exception e) {
            incomingOrderRepository.markAsFailed(record.getId(),
                    "Kafka publish failed: " + e.getMessage());
            log.error("Failed to publish order to Kafka: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to process order — please retry", e);
        }

        return OmsAckResponse.builder()
                .omsOrderId(request.getOmsOrderId())
                .dmsOrderId(record.getId().toString())
                .trackingCode(trackingCode)
                .status("RECEIVED")
                .message("Order received and queued for processing")
                .receivedAt(LocalDateTime.now())
                .build();
    }

    // ── Cancel Order ──────────────────────────────────────────────

    @Override
    @Transactional
    public void cancelOrder(OmsOrderCancelRequest request) {
        OmsIncomingOrder record = incomingOrderRepository
                .findByOmsOrderId(request.getOmsOrderId())
                .orElseThrow(() -> new OrderNotFoundException(
                        "Order not found: " + request.getOmsOrderId()));

        eventProducer.publishOrderCancelled(
                request.getOmsOrderId(),
                record.getDmsOrderId(),
                record.getStoreCode(),
                request.getCancellationReason(),
                request.getCancellationNotes()
        );

        log.info("Order cancellation published: omsOrderId={}", request.getOmsOrderId());
    }

    // ── Helpers ───────────────────────────────────────────────────

    private String generateTrackingCode(String storeCode) {
        String prefix = storeCode != null && storeCode.length() >= 3
                ? storeCode.substring(0, 3).toUpperCase()
                : "DMS";
        String suffix = UUID.randomUUID().toString()
                .replace("-", "").substring(0, 10).toUpperCase();
        return prefix + "-" + suffix;
    }
}
