package com.dms.order.service;

import com.dms.order.dto.request.*;
import com.dms.order.dto.response.*;
import com.dms.order.enums.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface OrderService {

    // From Kafka (OMS Bridge)
    OrderResponse createOrderFromOmsEvent(Map<String, Object> omsPayload);
    void cancelByOmsOrderId(String omsOrderId, String reason);

    // Queries
    OrderResponse getOrderById(UUID orderId);
    OrderResponse getOrderByTracking(String trackingCode);
    OrderResponse getOrderByOmsId(String omsOrderId);
    Page<OrderSummaryResponse> searchOrders(UUID storeId, UUID driverId, OrderStatus status,
                                            OrderType orderType, PaymentType paymentType,
                                            LocalDateTime from, LocalDateTime to,
                                            String search, Pageable pageable);
    List<StatusHistoryResponse> getStatusHistory(UUID orderId);

    // Lifecycle transitions
    OrderResponse updateStatus(UUID orderId, UpdateStatusRequest request, String actorId, String actorRole);
    OrderResponse assignDriver(UUID orderId, AssignDriverRequest request, String actorId);
    OrderResponse cancelOrder(UUID orderId, CancelOrderRequest request, String actorId, String actorRole);
    OrderResponse rescheduleOrder(UUID orderId, RescheduleRequest request, String actorId);
    OrderResponse retryDelivery(UUID orderId, String actorId);

    // Store-facing
    OrderResponse markPackageReady(UUID orderId, String actorId);

    // SLA
    void checkAndMarkSlaBreaches();
}
