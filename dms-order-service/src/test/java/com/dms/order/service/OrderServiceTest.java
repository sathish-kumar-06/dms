package com.dms.order.service;

import com.dms.order.dto.request.*;
import com.dms.order.dto.response.OrderResponse;
import com.dms.order.entity.*;
import com.dms.order.enums.*;
import com.dms.order.exception.*;
import com.dms.order.kafka.producer.OrderEventProducer;
import com.dms.order.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService Tests")
class OrderServiceTest {

    @Mock private DeliveryOrderRepository orderRepository;
    @Mock private OrderStatusHistoryRepository historyRepository;
    @Mock private OrderItemRepository itemRepository;
    @Mock private OrderEventProducer eventProducer;

    @InjectMocks private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(orderService, "trackingBaseUrl", "https://track.dms.com");
        ReflectionTestUtils.setField(orderService, "slaStandard",  24);
        ReflectionTestUtils.setField(orderService, "slaExpress",    4);
        ReflectionTestUtils.setField(orderService, "slaSameDay",    8);
        ReflectionTestUtils.setField(orderService, "slaScheduled", 48);
    }

    // ── Helpers ───────────────────────────────────────────────────

    private DeliveryOrder buildOrder(OrderStatus status) {
        return DeliveryOrder.builder()
                .id(UUID.randomUUID())
                .omsOrderId("OMS-001")
                .trackingCode("STR-ABCDE12345")
                .storeCode("STR-001")
                .storeId(UUID.randomUUID())
                .customerName("Ahmed Al-Rashid")
                .customerPhone("+966501234567")
                .deliveryAddressLine1("123 King Fahd Rd")
                .deliveryCity("Riyadh")
                .deliveryCountry("SA")
                .status(status)
                .orderType(OrderType.STANDARD)
                .priority(Priority.NORMAL)
                .paymentType(PaymentType.PREPAID)
                .currency("SAR")
                .slaHours(24)
                .slaBreachAt(LocalDateTime.now().plusHours(20))
                .isSlaBreached(false)
                .retryCount(0)
                .maxRetries(3)
                .packageCount(1)
                .isFragile(false)
                .requiresRefrigeration(false)
                .dispatchMethod(DispatchMethod.AUTO)
                .items(new ArrayList<>())
                .statusHistory(new ArrayList<>())
                .build();
    }

    // ── createOrderFromOmsEvent ───────────────────────────────────

    @Test
    @DisplayName("createOrderFromOmsEvent - new order is persisted and Kafka event published")
    void createOrder_newOrder_persistsAndPublishes() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("omsOrderId",  "OMS-NEW-001");
        payload.put("omsOrderRef", "REF-001");
        payload.put("storeCode",   "STR-042");
        payload.put("invoice",     Map.of("currency", "SAR"));
        payload.put("customer",    Map.of("name", "Ahmed", "phone", "+966501234567"));
        payload.put("deliveryAddress", Map.of("line1", "123 Rd", "city", "Riyadh", "country", "SA"));
        payload.put("orderDetails", Map.of("orderType", "STANDARD", "paymentType", "PREPAID"));
        payload.put("packageInfo", Map.of("count", 1));
        payload.put("items",       List.of());

        when(orderRepository.existsByOmsOrderId("OMS-NEW-001")).thenReturn(false);

        DeliveryOrder saved = buildOrder(OrderStatus.OMS_RECEIVED);
        saved.setOmsOrderId("OMS-NEW-001");
        when(orderRepository.save(any())).thenReturn(saved);
        when(historyRepository.save(any())).thenReturn(new OrderStatusHistory());

        OrderResponse response = orderService.createOrderFromOmsEvent(payload);

        assertThat(response).isNotNull();
        assertThat(response.getStatus()).isEqualTo(OrderStatus.OMS_RECEIVED);
        verify(orderRepository).save(any(DeliveryOrder.class));
        verify(eventProducer).publishStatusChanged(any(), isNull(), eq("system"));
    }

    @Test
    @DisplayName("createOrderFromOmsEvent - duplicate omsOrderId returns existing order")
    void createOrder_duplicate_returnsExisting() {
        DeliveryOrder existing = buildOrder(OrderStatus.STORE_NOTIFIED);
        when(orderRepository.existsByOmsOrderId("OMS-001")).thenReturn(true);
        when(orderRepository.findByOmsOrderId("OMS-001")).thenReturn(Optional.of(existing));

        OrderResponse response = orderService.createOrderFromOmsEvent(Map.of("omsOrderId", "OMS-001"));

        assertThat(response.getStatus()).isEqualTo(OrderStatus.STORE_NOTIFIED);
        verify(orderRepository, never()).save(any());
    }

    // ── updateStatus ──────────────────────────────────────────────

    @Test
    @DisplayName("updateStatus - valid transition OMS_RECEIVED → STORE_NOTIFIED succeeds")
    void updateStatus_validTransition_succeeds() {
        DeliveryOrder order = buildOrder(OrderStatus.OMS_RECEIVED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenReturn(order);
        when(historyRepository.save(any())).thenReturn(new OrderStatusHistory());

        UpdateStatusRequest req = new UpdateStatusRequest();
        req.setStatus(OrderStatus.STORE_NOTIFIED);

        orderService.updateStatus(order.getId(), req, null, "ADMIN");

        verify(orderRepository).save(argThat(o -> o.getStatus() == OrderStatus.STORE_NOTIFIED));
        verify(eventProducer).publishStatusChanged(any(), eq(OrderStatus.OMS_RECEIVED), eq("ADMIN"));
    }

    @Test
    @DisplayName("updateStatus - invalid transition throws InvalidStatusTransitionException")
    void updateStatus_invalidTransition_throws() {
        DeliveryOrder order = buildOrder(OrderStatus.OMS_RECEIVED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        UpdateStatusRequest req = new UpdateStatusRequest();
        req.setStatus(OrderStatus.DELIVERED); // illegal jump

        assertThatThrownBy(() -> orderService.updateStatus(order.getId(), req, null, "ADMIN"))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    @DisplayName("updateStatus - terminal status blocks all further transitions")
    void updateStatus_terminalStatus_blocked() {
        DeliveryOrder delivered = buildOrder(OrderStatus.DELIVERED);
        when(orderRepository.findById(delivered.getId())).thenReturn(Optional.of(delivered));

        UpdateStatusRequest req = new UpdateStatusRequest();
        req.setStatus(OrderStatus.CANCELLED);

        assertThatThrownBy(() -> orderService.updateStatus(delivered.getId(), req, null, "ADMIN"))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    // ── cancelOrder ───────────────────────────────────────────────

    @Test
    @DisplayName("cancelOrder - cancellable order is cancelled and OMS notified")
    void cancelOrder_valid_cancelsAndNotifiesOms() {
        DeliveryOrder order = buildOrder(OrderStatus.STORE_NOTIFIED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenReturn(order);
        when(historyRepository.save(any())).thenReturn(new OrderStatusHistory());

        CancelOrderRequest req = new CancelOrderRequest();
        req.setReason("Customer request");

        orderService.cancelOrder(order.getId(), req, null, "ADMIN");

        verify(orderRepository).save(argThat(o -> o.getStatus() == OrderStatus.CANCELLED));
        verify(eventProducer).publishOmsCallback(any(), any());
    }

    @Test
    @DisplayName("cancelOrder - already DELIVERED order throws exception")
    void cancelOrder_delivered_throws() {
        DeliveryOrder order = buildOrder(OrderStatus.DELIVERED);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        CancelOrderRequest req = new CancelOrderRequest();
        req.setReason("Too late");

        assertThatThrownBy(() -> orderService.cancelOrder(order.getId(), req, null, "ADMIN"))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    // ── retryDelivery ─────────────────────────────────────────────

    @Test
    @DisplayName("retryDelivery - failed order with retries left re-dispatches")
    void retryDelivery_valid_redispatches() {
        DeliveryOrder order = buildOrder(OrderStatus.DELIVERY_FAILED);
        order.setRetryCount(1);
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenReturn(order);
        when(historyRepository.save(any())).thenReturn(new OrderStatusHistory());

        orderService.retryDelivery(order.getId(), null);

        verify(eventProducer).publishDispatchRequested(any());
        verify(orderRepository).save(argThat(o -> o.getRetryCount() == 2));
    }

    @Test
    @DisplayName("retryDelivery - exhausted retries throws")
    void retryDelivery_exhausted_throws() {
        DeliveryOrder order = buildOrder(OrderStatus.DELIVERY_FAILED);
        order.setRetryCount(3); // = maxRetries
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.retryDelivery(order.getId(), null))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    // ── StatusTransitionValidator ─────────────────────────────────

    @Test
    @DisplayName("StatusTransitionValidator - all terminal states reject transitions")
    void validator_terminalStates_rejectAll() {
        for (OrderStatus terminal : List.of(OrderStatus.DELIVERED, OrderStatus.CANCELLED, OrderStatus.RETURNED_TO_STORE)) {
            assertThat(StatusTransitionValidator.isValid(terminal, OrderStatus.OMS_RECEIVED)).isFalse();
            assertThat(StatusTransitionValidator.isValid(terminal, OrderStatus.STORE_NOTIFIED)).isFalse();
        }
    }

    @Test
    @DisplayName("StatusTransitionValidator - PICKED_UP can only go to IN_TRANSIT")
    void validator_pickedUp_onlyToInTransit() {
        assertThat(StatusTransitionValidator.isValid(OrderStatus.PICKED_UP, OrderStatus.IN_TRANSIT)).isTrue();
        assertThat(StatusTransitionValidator.isValid(OrderStatus.PICKED_UP, OrderStatus.DELIVERED)).isFalse();
        assertThat(StatusTransitionValidator.isValid(OrderStatus.PICKED_UP, OrderStatus.CANCELLED)).isFalse();
    }
}
