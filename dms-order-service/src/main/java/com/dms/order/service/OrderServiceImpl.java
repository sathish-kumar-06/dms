package com.dms.order.service;

import com.dms.order.dto.request.*;
import com.dms.order.dto.response.*;
import com.dms.order.entity.*;
import com.dms.order.enums.*;
import com.dms.order.exception.*;
import com.dms.order.kafka.producer.OrderEventProducer;
import com.dms.order.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {

    private final DeliveryOrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OrderItemRepository itemRepository;
    private final OrderEventProducer eventProducer;

    @Value("${app.tracking.base-url}")
    private String trackingBaseUrl;

    @Value("${app.sla.standard-hours}")  private int slaStandard;
    @Value("${app.sla.express-hours}")   private int slaExpress;
    @Value("${app.sla.same-day-hours}")  private int slaSameDay;
    @Value("${app.sla.scheduled-hours}") private int slaScheduled;

    // ═══════════════════════════════════════════════════════════════
    // CREATE FROM OMS EVENT
    // ═══════════════════════════════════════════════════════════════

    @Override
    @Transactional
    public OrderResponse createOrderFromOmsEvent(Map<String, Object> payload) {
        String omsOrderId = str(payload, "omsOrderId");

        // Idempotency — Kafka may redeliver
        if (orderRepository.existsByOmsOrderId(omsOrderId)) {
            log.warn("Order already exists for omsOrderId={}, skipping", omsOrderId);
            return OrderResponse.from(orderRepository.findByOmsOrderId(omsOrderId).orElseThrow());
        }

        // ① Determine SLA
        String orderTypeStr = str(payload, "orderDetails.orderType");
        OrderType orderType = parseEnum(OrderType.class, orderTypeStr, OrderType.STANDARD);
        int slaHours = resolveSla(orderType);

        // ② Generate tracking code from store code prefix
        String storeCode = str(payload, "storeCode");
        String trackingCode = generateTrackingCode(storeCode);

        // ③ Build the order
        @SuppressWarnings("unchecked")
        Map<String, Object> invoice  = (Map<String, Object>) payload.getOrDefault("invoice", Map.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> customer = (Map<String, Object>) payload.getOrDefault("customer", Map.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> address  = (Map<String, Object>) payload.getOrDefault("deliveryAddress", Map.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> details  = (Map<String, Object>) payload.getOrDefault("orderDetails", Map.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> pkg      = (Map<String, Object>) payload.getOrDefault("packageInfo", Map.of());

        DeliveryOrder order = DeliveryOrder.builder()
                .omsOrderId(omsOrderId)
                .omsOrderRef(str(payload, "omsOrderRef"))
                .trackingCode(trackingCode)
                .trackingUrl(trackingBaseUrl + "/" + trackingCode)
                .storeCode(storeCode)
                .storeId(parseUuid(str(payload, "storeId")))
                // Invoice
                .invoiceNumber(str(invoice, "invoiceNumber"))
                .invoiceDate(parseDate(str(invoice, "invoiceDate")))
                .invoiceAmount(parseBigDecimal(invoice.get("invoiceAmount")))
                .taxAmount(parseBigDecimal(invoice.get("taxAmount")))
                .totalAmount(parseBigDecimal(invoice.get("totalAmount")))
                .currency(strOrDefault(invoice, "currency", "SAR"))
                .invoicePdfUrl(str(invoice, "invoicePdfUrl"))
                // Customer
                .customerName(str(customer, "name"))
                .customerPhone(str(customer, "phone"))
                .customerPhoneAlt(str(customer, "phoneAlt"))
                .customerEmail(str(customer, "email"))
                // Address
                .deliveryAddressLine1(str(address, "line1"))
                .deliveryAddressLine2(str(address, "line2"))
                .deliveryCity(str(address, "city"))
                .deliveryState(str(address, "state"))
                .deliveryCountry(strOrDefault(address, "country", "SA"))
                .deliveryPostalCode(str(address, "postalCode"))
                .deliveryLatitude(parseBigDecimal(address.get("latitude")))
                .deliveryLongitude(parseBigDecimal(address.get("longitude")))
                .deliveryAddressNotes(str(address, "notes"))
                // Order details
                .orderType(orderType)
                .priority(parseEnum(Priority.class, str(details, "priority"), Priority.NORMAL))
                .paymentType(parseEnum(PaymentType.class, str(details, "paymentType"), PaymentType.PREPAID))
                .codAmount(parseBigDecimal(details.get("codAmount")))
                .specialInstructions(str(details, "specialInstructions"))
                .scheduledDeliveryAt(parseDateTime(str(details, "scheduledDeliveryAt")))
                .deliveryWindowStart(parseDateTime(str(details, "deliveryWindowStart")))
                .deliveryWindowEnd(parseDateTime(str(details, "deliveryWindowEnd")))
                // Package
                .packageType(str(pkg, "type"))
                .packageWeightKg(parseBigDecimal(pkg.get("weightKg")))
                .packageLengthCm(parseBigDecimal(pkg.get("lengthCm")))
                .packageWidthCm(parseBigDecimal(pkg.get("widthCm")))
                .packageHeightCm(parseBigDecimal(pkg.get("heightCm")))
                .packageCount(parseInteger(pkg.get("count"), 1))
                .isFragile(parseBoolean(pkg.get("isFragile"), false))
                .requiresRefrigeration(parseBoolean(pkg.get("requiresRefrigeration"), false))
                // SLA
                .slaHours(slaHours)
                .slaBreachAt(LocalDateTime.now().plusHours(slaHours))
                .status(OrderStatus.OMS_RECEIVED)
                .createdBy("oms-bridge")
                .build();

        order = orderRepository.save(order);

        // ④ Persist items
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> itemsList = (List<Map<String, Object>>) payload.getOrDefault("items", List.of());
        if (!itemsList.isEmpty()) {
            final DeliveryOrder savedOrder = order;
            List<OrderItem> items = itemsList.stream().map(i -> OrderItem.builder()
                    .order(savedOrder)
                    .omsItemId(str(i, "omsItemId"))
                    .sku(str(i, "sku"))
                    .itemName(str(i, "itemName"))
                    .quantity(parseInteger(i.get("quantity"), 1))
                    .unitPrice(parseBigDecimal(i.get("unitPrice")))
                    .totalPrice(parseBigDecimal(i.get("totalPrice")))
                    .weightKg(parseBigDecimal(i.get("weightKg")))
                    .build()
            ).collect(Collectors.toList());
            itemRepository.saveAll(items);
        }

        // ⑤ Record first status history entry
        recordHistory(order, null, null, "system", "ORDER_CREATED");

        // ⑥ Publish status changed event — Store Service will listen and notify the store
        eventProducer.publishStatusChanged(order, null, "system");

        log.info("Order created from OMS: trackingCode={}, omsOrderId={}", trackingCode, omsOrderId);
        return OrderResponse.from(order);
    }

    // ═══════════════════════════════════════════════════════════════
    // QUERIES
    // ═══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(UUID orderId) {
        return OrderResponse.from(findOrder(orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderByTracking(String trackingCode) {
        return OrderResponse.from(orderRepository.findByTrackingCode(trackingCode)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + trackingCode)));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderByOmsId(String omsOrderId) {
        return OrderResponse.from(orderRepository.findByOmsOrderId(omsOrderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + omsOrderId)));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderSummaryResponse> searchOrders(UUID storeId, UUID driverId, OrderStatus status,
                                                    OrderType orderType, PaymentType paymentType,
                                                    LocalDateTime from, LocalDateTime to,
                                                    String search, Pageable pageable) {
        return orderRepository.searchOrders(storeId, driverId, status, orderType, paymentType, from, to, search, pageable)
                .map(OrderSummaryResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StatusHistoryResponse> getStatusHistory(UUID orderId) {
        findOrder(orderId);
        return historyRepository.findByOrderIdOrderByCreatedAtAsc(orderId)
                .stream().map(StatusHistoryResponse::from).collect(Collectors.toList());
    }

    // ═══════════════════════════════════════════════════════════════
    // STATUS TRANSITIONS
    // ═══════════════════════════════════════════════════════════════

    @Override
    @Transactional
    public OrderResponse updateStatus(UUID orderId, UpdateStatusRequest req, String actorId, String actorRole) {
        DeliveryOrder order = findOrder(orderId);
        validateTransition(order, req.getStatus());

        OrderStatus previous = order.getStatus();
        order.setPreviousStatus(previous);
        order.setStatus(req.getStatus());

        // Enrich timestamps based on new status
        switch (req.getStatus()) {
            case PICKED_UP          -> order.setActualPickupAt(LocalDateTime.now());
            case DELIVERED          -> order.setActualDeliveryAt(LocalDateTime.now());
            case DELIVERY_FAILED    -> {
                order.setFailureReason(req.getFailureReason());
                order.setFailureNotes(req.getNotes());
            }
            default -> {}
        }

        order = orderRepository.save(order);

        // History entry with GPS
        OrderStatusHistory history = recordHistoryWithGps(order, previous,
                actorId != null ? UUID.fromString(actorId) : null, actorRole,
                req.getLatitude(), req.getLongitude(), req.getNotes());

        // ① Notify OMS via Kafka for customer-facing statuses
        if (shouldNotifyOms(req.getStatus())) {
            eventProducer.publishOmsCallback(order, Map.of());
            historyRepository.markOmsNotified(history.getId());
        }

        // ② Trigger dispatch when ready
        if (req.getStatus() == OrderStatus.READY_TO_DISPATCH) {
            eventProducer.publishDispatchRequested(order);
        }

        // ③ Customer notification
        eventProducer.publishNotification(order, req.getStatus().name());

        // ④ Broadcast status change to all subscribers
        eventProducer.publishStatusChanged(order, previous, actorRole);

        log.info("Order {} status: {} → {}", order.getTrackingCode(), previous, req.getStatus());
        return OrderResponse.from(order);
    }

    @Override
    @Transactional
    public OrderResponse assignDriver(UUID orderId, AssignDriverRequest req, String actorId) {
        DeliveryOrder order = findOrder(orderId);

        if (order.getStatus() != OrderStatus.READY_TO_DISPATCH
                && order.getStatus() != OrderStatus.DELIVERY_FAILED
                && order.getStatus() != OrderStatus.RESCHEDULED) {
            throw new InvalidStatusTransitionException(
                    "Cannot assign driver when order is in status: " + order.getStatus());
        }

        OrderStatus previous = order.getStatus();
        orderRepository.assignDriver(orderId, req.getDriverId(),
                req.getDriverType(), req.getVendorId(), req.getVehicleId());

        // Reload after modifying query
        order = findOrder(orderId);
        recordHistory(order, previous, actorId != null ? UUID.fromString(actorId) : null,
                "DISPATCHER", "Driver assigned: " + req.getDriverId());

        eventProducer.publishStatusChanged(order, previous, "DISPATCHER");
        eventProducer.publishNotification(order, "DRIVER_ASSIGNED");

        log.info("Driver {} assigned to order {}", req.getDriverId(), order.getTrackingCode());
        return OrderResponse.from(order);
    }

    @Override
    @Transactional
    public OrderResponse markPackageReady(UUID orderId, String actorId) {
        UpdateStatusRequest req = new UpdateStatusRequest();
        req.setStatus(OrderStatus.PACKAGE_READY);
        req.setNotes("Package ready for pickup");
        return updateStatus(orderId, req, actorId, "STORE_STAFF");
    }

    @Override
    @Transactional
    public OrderResponse cancelOrder(UUID orderId, CancelOrderRequest req, String actorId, String actorRole) {
        DeliveryOrder order = findOrder(orderId);

        if (order.getStatus().isTerminal()) {
            throw new InvalidStatusTransitionException(
                    "Cannot cancel order in terminal status: " + order.getStatus());
        }
        if (!StatusTransitionValidator.isValid(order.getStatus(), OrderStatus.CANCELLED)) {
            throw new InvalidStatusTransitionException(
                    "Cannot cancel order in status: " + order.getStatus());
        }

        OrderStatus previous = order.getStatus();
        order.setPreviousStatus(previous);
        order.setStatus(OrderStatus.CANCELLED);
        order.setFailureReason(req.getReason());
        order.setFailureNotes(req.getNotes());
        order = orderRepository.save(order);

        recordHistory(order, previous, actorId != null ? UUID.fromString(actorId) : null,
                actorRole, "CANCELLED: " + req.getReason());

        eventProducer.publishOmsCallback(order, Map.of());
        eventProducer.publishStatusChanged(order, previous, actorRole);
        eventProducer.publishNotification(order, "CANCELLED");

        log.info("Order {} cancelled by {}: {}", order.getTrackingCode(), actorRole, req.getReason());
        return OrderResponse.from(order);
    }

    @Override
    @Transactional
    public OrderResponse rescheduleOrder(UUID orderId, RescheduleRequest req, String actorId) {
        DeliveryOrder order = findOrder(orderId);

        if (order.getStatus() != OrderStatus.DELIVERY_FAILED
                && order.getStatus() != OrderStatus.RESCHEDULED) {
            throw new InvalidStatusTransitionException(
                    "Can only reschedule DELIVERY_FAILED or already RESCHEDULED orders");
        }

        OrderStatus previous = order.getStatus();
        order.setPreviousStatus(previous);
        order.setStatus(OrderStatus.RESCHEDULED);
        order.setScheduledDeliveryAt(req.getScheduledDeliveryAt());
        order.setDeliveryWindowStart(req.getDeliveryWindowStart());
        order.setDeliveryWindowEnd(req.getDeliveryWindowEnd());

        // Reset SLA from new scheduled time
        LocalDateTime newSlaBase = req.getScheduledDeliveryAt();
        order.setSlaBreachAt(newSlaBase.plusHours(order.getSlaHours()));
        order.setIsSlaBreached(false);
        order = orderRepository.save(order);

        recordHistory(order, previous, actorId != null ? UUID.fromString(actorId) : null,
                "DISPATCHER", "Rescheduled to: " + req.getScheduledDeliveryAt() + (req.getReason() != null ? " — " + req.getReason() : ""));

        eventProducer.publishStatusChanged(order, previous, "DISPATCHER");
        eventProducer.publishOmsCallback(order, Map.of());
        eventProducer.publishNotification(order, "RESCHEDULED");

        return OrderResponse.from(order);
    }

    @Override
    @Transactional
    public OrderResponse retryDelivery(UUID orderId, String actorId) {
        DeliveryOrder order = findOrder(orderId);

        if (!order.isRetryable()) {
            throw new InvalidStatusTransitionException(
                    "Order cannot be retried. Status=" + order.getStatus()
                    + ", retries=" + order.getRetryCount() + "/" + order.getMaxRetries());
        }

        order.setRetryCount(order.getRetryCount() + 1);
        order.setStatus(OrderStatus.READY_TO_DISPATCH);
        order.setPreviousStatus(OrderStatus.DELIVERY_FAILED);
        order.setDriverId(null);
        order = orderRepository.save(order);

        recordHistory(order, OrderStatus.DELIVERY_FAILED,
                actorId != null ? UUID.fromString(actorId) : null,
                "DISPATCHER", "Retry attempt " + order.getRetryCount());

        eventProducer.publishDispatchRequested(order);
        eventProducer.publishStatusChanged(order, OrderStatus.DELIVERY_FAILED, "DISPATCHER");

        log.info("Retry {} for order {}", order.getRetryCount(), order.getTrackingCode());
        return OrderResponse.from(order);
    }

    @Override
    @Transactional
    public void cancelByOmsOrderId(String omsOrderId, String reason) {
        orderRepository.findByOmsOrderId(omsOrderId).ifPresent(order -> {
            if (!order.getStatus().isTerminal()) {
                CancelOrderRequest req = new CancelOrderRequest();
                req.setReason(reason);
                cancelOrder(order.getId(), req, null, "OMS");
            }
        });
    }

    // ═══════════════════════════════════════════════════════════════
    // SLA
    // ═══════════════════════════════════════════════════════════════

    @Override
    @Transactional
    public void checkAndMarkSlaBreaches() {
        List<DeliveryOrder> breached = orderRepository.findBreachedSlaOrders(LocalDateTime.now());
        breached.forEach(order -> {
            orderRepository.markSlaBreached(order.getId());
            log.warn("SLA breached for order {}", order.getTrackingCode());
            eventProducer.publishNotification(order, "SLA_BREACHED");
        });
        if (!breached.isEmpty()) {
            log.info("Marked {} orders as SLA breached", breached.size());
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // PRIVATE HELPERS
    // ═══════════════════════════════════════════════════════════════

    private DeliveryOrder findOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException("Order not found: " + orderId));
    }

    private void validateTransition(DeliveryOrder order, OrderStatus newStatus) {
        if (!order.canTransitionTo(newStatus)) {
            throw new InvalidStatusTransitionException(
                    "Cannot transition from " + order.getStatus() + " to " + newStatus
                    + ". Allowed: " + StatusTransitionValidator.getAllowedTransitions(order.getStatus()));
        }
    }

    private OrderStatusHistory recordHistory(DeliveryOrder order, OrderStatus previous,
                                             UUID changedBy, String role, String notes) {
        return recordHistoryWithGps(order, previous, changedBy, role, null, null, notes);
    }

    private OrderStatusHistory recordHistoryWithGps(DeliveryOrder order, OrderStatus previous,
                                                     UUID changedBy, String role,
                                                     BigDecimal lat, BigDecimal lon, String notes) {
        OrderStatusHistory h = OrderStatusHistory.builder()
                .order(order)
                .status(order.getStatus())
                .previousStatus(previous)
                .changedBy(changedBy)
                .changedByRole(role)
                .latitude(lat)
                .longitude(lon)
                .notes(notes)
                .build();
        return historyRepository.save(h);
    }

    private boolean shouldNotifyOms(OrderStatus status) {
        return switch (status) {
            case STORE_NOTIFIED, PICKED_UP, IN_TRANSIT,
                 DELIVERED, DELIVERY_FAILED, CANCELLED,
                 RETURNED_TO_STORE, RESCHEDULED -> true;
            default -> false;
        };
    }

    private int resolveSla(OrderType type) {
        return switch (type) {
            case EXPRESS   -> slaExpress;
            case SAME_DAY  -> slaSameDay;
            case SCHEDULED -> slaScheduled;
            default        -> slaStandard;
        };
    }

    private String generateTrackingCode(String storeCode) {
        String prefix = (storeCode != null && storeCode.length() >= 3)
                ? storeCode.substring(0, 3).toUpperCase() : "DMS";
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        return prefix + "-" + suffix;
    }

    // ── Type-safe map extraction helpers ─────────────────
    private String str(Map<String, Object> m, String key) {
        if (m == null) return null;
        // Support dot-notation for nested keys
        if (key.contains(".")) {
            String[] parts = key.split("\\.", 2);
            Object nested = m.get(parts[0]);
            if (nested instanceof Map<?,?> nestedMap) {
                @SuppressWarnings("unchecked")
                String result = str((Map<String, Object>) nestedMap, parts[1]);
                return result;
            }
            return null;
        }
        Object v = m.get(key);
        return v != null ? v.toString() : null;
    }

    private String strOrDefault(Map<String, Object> m, String key, String defaultVal) {
        String v = str(m, key);
        return v != null ? v : defaultVal;
    }

    private BigDecimal parseBigDecimal(Object v) {
        if (v == null) return null;
        try { return new BigDecimal(v.toString()); } catch (Exception e) { return null; }
    }

    private Integer parseInteger(Object v, int defaultVal) {
        if (v == null) return defaultVal;
        try { return Integer.parseInt(v.toString()); } catch (Exception e) { return defaultVal; }
    }

    private Boolean parseBoolean(Object v, boolean defaultVal) {
        if (v == null) return defaultVal;
        return Boolean.parseBoolean(v.toString());
    }

    private UUID parseUuid(String s) {
        if (s == null) return null;
        try { return UUID.fromString(s); } catch (Exception e) { return null; }
    }

    private LocalDate parseDate(String s) {
        if (s == null) return null;
        try { return LocalDate.parse(s.substring(0, 10)); } catch (Exception e) { return null; }
    }

    private LocalDateTime parseDateTime(String s) {
        if (s == null) return null;
        try { return LocalDateTime.parse(s); } catch (Exception e) { return null; }
    }

    private <E extends Enum<E>> E parseEnum(Class<E> cls, String val, E defaultVal) {
        if (val == null) return defaultVal;
        try { return Enum.valueOf(cls, val.toUpperCase()); } catch (Exception e) { return defaultVal; }
    }
}
