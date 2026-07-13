package com.dms.dispatch.service;

import com.dms.dispatch.entity.DispatchAttempt;
import com.dms.dispatch.enums.DispatchMethod;
import com.dms.dispatch.enums.DispatchStatus;
import com.dms.dispatch.exception.*;
import com.dms.dispatch.kafka.producer.DispatchEventProducer;
import com.dms.dispatch.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Dispatch Service Tests")
class DispatchServiceTest {

    @Mock private DispatchAttemptRepository attemptRepository;
    @Mock private DispatchOfferRepository   offerRepository;
    @Mock private DriverCandidateCache      driverCache;
    @Mock private DriverScoringEngine       scoringEngine;
    @Mock private DispatchEventProducer     eventProducer;

    @InjectMocks private DispatchService dispatchService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(dispatchService, "autoAcceptTimeoutSeconds", 60);
        ReflectionTestUtils.setField(dispatchService, "broadcastTimeoutSeconds",  120);
        ReflectionTestUtils.setField(dispatchService, "autoCandidatesLimit",      5);
        ReflectionTestUtils.setField(dispatchService, "maxAutoRounds",            3);
    }

    private DispatchAttempt buildAttempt(DispatchStatus status, DispatchMethod method) {
        return DispatchAttempt.builder()
                .id(UUID.randomUUID())
                .orderId(UUID.randomUUID())
                .trackingCode("STR-ABCD1234")
                .storeCode("STR-001")
                .city("Riyadh")
                .priority("NORMAL")
                .dispatchMethod(method)
                .status(status)
                .attemptNumber(1)
                .totalOffersSent(0)
                .roundsCompleted(0)
                .requiresRefrigeration(false)
                .offers(new ArrayList<>())
                .build();
    }

    private DriverCandidate buildCandidate(String code, double rating, double distKm) {
        return DriverCandidate.builder()
                .driverId(UUID.randomUUID())
                .driverCode(code)
                .driverType("OWN_DRIVER")
                .avgRating(rating)
                .successRate(95.0)
                .distanceKm(distKm)
                .score(0.85)
                .build();
    }

    // ── createAttempt idempotency ─────────────────────────────────

    @Test
    @DisplayName("createAttempt - duplicate orderId returns existing attempt")
    void createAttempt_duplicate_returnsExisting() {
        DispatchAttempt existing = buildAttempt(DispatchStatus.IN_PROGRESS, DispatchMethod.AUTO);
        when(attemptRepository.findByOrderIdAndStatusNot(existing.getOrderId(), DispatchStatus.CANCELLED))
                .thenReturn(Optional.of(existing));

        Map<String, Object> payload = Map.of("orderId", existing.getOrderId().toString(),
                "trackingCode", "STR-ABCD1234", "storeId", UUID.randomUUID().toString());

        DispatchAttempt result = dispatchService.createAttempt(payload);

        assertThat(result.getId()).isEqualTo(existing.getId());
        verify(attemptRepository, never()).save(any());
    }

    // ── handleDriverAccepted ──────────────────────────────────────

    @Test
    @DisplayName("handleDriverAccepted - marks attempt ASSIGNED and publishes event")
    void handleDriverAccepted_valid_assignsAndPublishes() {
        DispatchAttempt attempt = buildAttempt(DispatchStatus.IN_PROGRESS, DispatchMethod.AUTO);
        UUID driverId = UUID.randomUUID();

        when(attemptRepository.findById(attempt.getId())).thenReturn(Optional.of(attempt));

        var offer = com.dms.dispatch.entity.DispatchOffer.builder()
                .id(UUID.randomUUID()).attempt(attempt).orderId(attempt.getOrderId())
                .driverId(driverId).driverCode("DRV-001").offerRound(1)
                .status(com.dms.dispatch.enums.OfferStatus.SENT)
                .expiresAt(LocalDateTime.now().plusMinutes(1))
                .build();

        when(offerRepository.findByAttemptIdAndDriverIdAndStatus(attempt.getId(), driverId,
                com.dms.dispatch.enums.OfferStatus.SENT)).thenReturn(Optional.of(offer));

        dispatchService.handleDriverAccepted(attempt.getId(), driverId);

        verify(offerRepository).updateStatus(offer.getId(), com.dms.dispatch.enums.OfferStatus.ACCEPTED, null);
        verify(offerRepository).cancelOpenOffers(attempt.getId());
        verify(attemptRepository).markAssigned(eq(attempt.getId()), eq(DispatchStatus.ASSIGNED), eq(driverId), any());
        verify(eventProducer).publishDriverAssigned(any(), any());
    }

    @Test
    @DisplayName("handleDriverAccepted - ignores accept on terminal attempt")
    void handleDriverAccepted_terminalAttempt_ignored() {
        DispatchAttempt attempt = buildAttempt(DispatchStatus.ASSIGNED, DispatchMethod.AUTO);
        when(attemptRepository.findById(attempt.getId())).thenReturn(Optional.of(attempt));

        dispatchService.handleDriverAccepted(attempt.getId(), UUID.randomUUID());

        verify(offerRepository, never()).updateStatus(any(), any(), any());
    }

    @Test
    @DisplayName("handleDriverAccepted - no open offer throws DispatchException")
    void handleDriverAccepted_noOffer_throws() {
        DispatchAttempt attempt = buildAttempt(DispatchStatus.IN_PROGRESS, DispatchMethod.AUTO);
        UUID driverId = UUID.randomUUID();
        when(attemptRepository.findById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(offerRepository.findByAttemptIdAndDriverIdAndStatus(any(), any(), any()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> dispatchService.handleDriverAccepted(attempt.getId(), driverId))
                .isInstanceOf(DispatchException.class);
    }

    // ── cancelAttempt ─────────────────────────────────────────────

    @Test
    @DisplayName("cancelAttempt - cancels open offers and marks CANCELLED")
    void cancelAttempt_active_cancels() {
        DispatchAttempt attempt = buildAttempt(DispatchStatus.IN_PROGRESS, DispatchMethod.AUTO);
        when(attemptRepository.findByOrderIdAndStatusNot(attempt.getOrderId(), DispatchStatus.CANCELLED))
                .thenReturn(Optional.of(attempt));

        dispatchService.cancelAttempt(attempt.getOrderId(), "Order cancelled");

        verify(offerRepository).cancelOpenOffers(attempt.getId());
        verify(attemptRepository).markTerminal(attempt.getId(), DispatchStatus.CANCELLED, "Order cancelled");
    }
}

// ─────────────────────────────────────────────────────────────────────────────

@ExtendWith(MockitoExtension.class)
@DisplayName("DriverScoringEngine Tests")
class DriverScoringEngineTest {

    private DriverScoringEngine engine;

    @BeforeEach
    void setUp() {
        engine = new DriverScoringEngine();
        ReflectionTestUtils.setField(engine, "ratingWeight", 0.4);
        ReflectionTestUtils.setField(engine, "distanceWeight", 0.4);
        ReflectionTestUtils.setField(engine, "successRateWeight", 0.2);
    }

    private DispatchAttempt buildAttempt(String priority) {
        return DispatchAttempt.builder()
                .id(UUID.randomUUID()).orderId(UUID.randomUUID())
                .trackingCode("T-001").city("Riyadh").priority(priority)
                .requiresRefrigeration(false).dispatchMethod(DispatchMethod.AUTO)
                .status(DispatchStatus.IN_PROGRESS).offers(new ArrayList<>())
                .build();
    }

    private DriverCandidate candidate(double rating, double successRate, double lat, double lon) {
        return DriverCandidate.builder()
                .driverId(UUID.randomUUID()).driverCode("DRV-" + (int)(Math.random()*100))
                .avgRating(rating).successRate(successRate)
                .latitude(BigDecimal.valueOf(lat)).longitude(BigDecimal.valueOf(lon))
                .maxPayloadKg(30.0).hasRefrigeration(false)
                .build();
    }

    @Test
    @DisplayName("rankCandidates - closer higher-rated driver scores first")
    void rankCandidates_closerHigherRated_ranksFirst() {
        var closerBetter = candidate(4.8, 97, 24.71, 46.67);   // ~0 km from store
        var farWorse     = candidate(3.5, 80, 25.00, 46.90);   // farther

        var ranked = engine.rankCandidates(List.of(closerBetter, farWorse), buildAttempt("NORMAL"), 24.71, 46.67);

        assertThat(ranked.get(0).getDriverId()).isEqualTo(closerBetter.getDriverId());
        assertThat(ranked.get(0).getScore()).isGreaterThan(ranked.get(1).getScore());
    }

    @Test
    @DisplayName("rankCandidates - refrigeration filter removes ineligible driver")
    void rankCandidates_refrigerationRequired_filtersOut() {
        var coldCapable   = candidate(4.0, 90, 24.71, 46.67);
        coldCapable.setHasRefrigeration(true);
        var noRefrig      = candidate(4.9, 99, 24.71, 46.67);  // better rating but no refrigeration

        DispatchAttempt attempt = buildAttempt("NORMAL");
        attempt.setRequiresRefrigeration(true);

        var ranked = engine.rankCandidates(List.of(coldCapable, noRefrig), attempt, 24.71, 46.67);

        assertThat(ranked).hasSize(1);
        assertThat(ranked.get(0).getDriverId()).isEqualTo(coldCapable.getDriverId());
    }

    @Test
    @DisplayName("rankCandidates - empty pool returns empty list")
    void rankCandidates_emptyPool_returnsEmpty() {
        assertThat(engine.rankCandidates(List.of(), buildAttempt("NORMAL"), 0, 0)).isEmpty();
    }

    @Test
    @DisplayName("haversineKm - same point returns 0")
    void haversine_samePoint_returnsZero() {
        assertThat(DriverScoringEngine.haversineKm(24.71, 46.67, 24.71, 46.67)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("haversineKm - Riyadh to Jeddah is roughly 860 km")
    void haversine_riyadhToJeddah_approx860km() {
        double km = DriverScoringEngine.haversineKm(24.686, 46.722, 21.485, 39.193);
        assertThat(km).isBetween(840.0, 880.0);
    }
}
