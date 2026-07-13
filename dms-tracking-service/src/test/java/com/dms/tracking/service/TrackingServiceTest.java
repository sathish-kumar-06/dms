package com.dms.tracking.service;

import com.dms.tracking.entity.OrderTrackingSnapshot;
import com.dms.tracking.entity.TrackingEvent;
import com.dms.tracking.enums.TrackingEventType;
import com.dms.tracking.exception.TrackingNotFoundException;
import com.dms.tracking.kafka.producer.TrackingEventProducer;
import com.dms.tracking.repository.OrderTrackingSnapshotRepository;
import com.dms.tracking.repository.TrackingEventRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TrackingService Tests")
class TrackingServiceTest {

    @Mock private OrderTrackingSnapshotRepository snapshotRepository;
    @Mock private TrackingEventRepository         eventRepository;
    @Mock private TrackingSnapshotCache           cache;
    @Mock private EtaCalculator                   etaCalculator;
    @Mock private TrackingEventProducer           producer;
    @Mock private WebSocketBroadcaster            broadcaster;

    @InjectMocks private TrackingService trackingService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(trackingService, "staleLocationSeconds", 300);
        ReflectionTestUtils.setField(trackingService, "publicUrl", "https://track.dms.com");
    }

    private OrderTrackingSnapshot buildSnap(String status) {
        return OrderTrackingSnapshot.builder()
                .id(UUID.randomUUID())
                .orderId(UUID.randomUUID())
                .trackingCode("STR-TEST1234")
                .orderStatus(status)
                .build();
    }

    // ── getByOrderId ──────────────────────────────────────────────

    @Test
    @DisplayName("getByOrderId - cache hit returns without DB call")
    void getByOrderId_cacheHit_noDatabaseCall() {
        OrderTrackingSnapshot snap = buildSnap("IN_TRANSIT");
        when(cache.getByOrderId(snap.getOrderId())).thenReturn(Optional.of(snap));

        var result = trackingService.getByOrderId(snap.getOrderId());

        assertThat(result.getOrderId()).isEqualTo(snap.getOrderId());
        verifyNoInteractions(snapshotRepository);
    }

    @Test
    @DisplayName("getByOrderId - cache miss falls through to DB")
    void getByOrderId_cacheMiss_queriesDB() {
        OrderTrackingSnapshot snap = buildSnap("IN_TRANSIT");
        when(cache.getByOrderId(snap.getOrderId())).thenReturn(Optional.empty());
        when(snapshotRepository.findByOrderId(snap.getOrderId())).thenReturn(Optional.of(snap));

        var result = trackingService.getByOrderId(snap.getOrderId());

        assertThat(result.getOrderId()).isEqualTo(snap.getOrderId());
        verify(snapshotRepository).findByOrderId(snap.getOrderId());
    }

    @Test
    @DisplayName("getByOrderId - not found throws TrackingNotFoundException")
    void getByOrderId_notFound_throws() {
        UUID orderId = UUID.randomUUID();
        when(cache.getByOrderId(orderId)).thenReturn(Optional.empty());
        when(snapshotRepository.findByOrderId(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> trackingService.getByOrderId(orderId))
                .isInstanceOf(TrackingNotFoundException.class);
    }

    // ── onOrderStatusChanged ──────────────────────────────────────

    @Test
    @DisplayName("onOrderStatusChanged - new order creates snapshot")
    void onOrderStatusChanged_newOrder_createsSnapshot() {
        UUID orderId = UUID.randomUUID();
        Map<String, Object> event = new HashMap<>();
        event.put("orderId",      orderId.toString());
        event.put("status",       "DRIVER_ASSIGNED");
        event.put("trackingCode", "STR-ABCD1234");

        when(snapshotRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(snapshotRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        doNothing().when(cache).put(any());
        doNothing().when(broadcaster).broadcastStatusChange(any(), any());

        trackingService.onOrderStatusChanged(event);

        verify(snapshotRepository).save(argThat(s ->
                "DRIVER_ASSIGNED".equals(s.getOrderStatus()) &&
                "STR-ABCD1234".equals(s.getTrackingCode())));
        verify(eventRepository).save(argThat(e ->
                e.getEventType() == TrackingEventType.STATUS_CHANGED));
    }

    @Test
    @DisplayName("onOrderStatusChanged - DELIVERED sets deliveredAt milestone")
    void onOrderStatusChanged_delivered_setsMilestone() {
        OrderTrackingSnapshot existing = buildSnap("NEAR_DESTINATION");
        UUID orderId = existing.getOrderId();

        Map<String, Object> event = Map.of(
                "orderId", orderId.toString(),
                "status",  "DELIVERED",
                "trackingCode", existing.getTrackingCode()
        );

        when(snapshotRepository.findByOrderId(orderId)).thenReturn(Optional.of(existing));
        when(snapshotRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(eventRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        doNothing().when(cache).put(any());
        doNothing().when(broadcaster).broadcastStatusChange(any(), any());

        trackingService.onOrderStatusChanged(event);

        verify(snapshotRepository).save(argThat(s -> s.getDeliveredAt() != null));
    }

    // ── EtaCalculator unit tests ──────────────────────────────────

    @Nested
    @DisplayName("EtaCalculator")
    class EtaCalculatorTests {

        private EtaCalculator calc;

        @BeforeEach
        void setUp() {
            calc = new EtaCalculator();
            ReflectionTestUtils.setField(calc, "avgSpeedKmh", 30.0);
        }

        @Test
        @DisplayName("returns null when no driver location")
        void noDriverLocation_returnsNull() {
            OrderTrackingSnapshot snap = OrderTrackingSnapshot.builder()
                    .orderStatus("IN_TRANSIT")
                    .destLat(new BigDecimal("24.7136"))
                    .destLon(new BigDecimal("46.6753"))
                    .build();
            assertThat(calc.calculate(snap)).isNull();
        }

        @Test
        @DisplayName("calculates correct ETA when driver is en route")
        void enRoute_calculatesEta() {
            OrderTrackingSnapshot snap = OrderTrackingSnapshot.builder()
                    .orderStatus("IN_TRANSIT")
                    .driverLat(new BigDecimal("24.7000"))
                    .driverLon(new BigDecimal("46.6700"))
                    .destLat(new BigDecimal("24.7200"))
                    .destLon(new BigDecimal("46.6900"))
                    .build();

            var eta = calc.calculate(snap);

            assertThat(eta).isNotNull();
            assertThat(eta.etaMinutes()).isGreaterThan(0);
            assertThat(eta.estimatedArrival()).isAfter(java.time.LocalDateTime.now());
            assertThat(eta.navigatingToStore()).isFalse(); // IN_TRANSIT → going to customer
        }

        @Test
        @DisplayName("navigates to store when status is PICKUP_IN_PROGRESS")
        void pickupInProgress_navigatesToStore() {
            OrderTrackingSnapshot snap = OrderTrackingSnapshot.builder()
                    .orderStatus("PICKUP_IN_PROGRESS")
                    .driverLat(new BigDecimal("24.7000"))
                    .driverLon(new BigDecimal("46.6700"))
                    .storeLat(new BigDecimal("24.7100"))
                    .storeLon(new BigDecimal("46.6800"))
                    .destLat(new BigDecimal("24.7500"))
                    .destLon(new BigDecimal("46.7000"))
                    .build();

            var eta = calc.calculate(snap);

            assertThat(eta).isNotNull();
            assertThat(eta.navigatingToStore()).isTrue();
        }

        @Test
        @DisplayName("Haversine: same point → 0 km")
        void haversine_samePoint_zero() {
            assertThat(EtaCalculator.haversineKm(24.71, 46.67, 24.71, 46.67)).isEqualTo(0.0);
        }
    }
}
