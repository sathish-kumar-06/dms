package com.dms.dispatch.service;

import com.dms.dispatch.dto.request.ManualAssignRequest;
import com.dms.dispatch.dto.response.DispatchAttemptResponse;
import com.dms.dispatch.entity.*;
import com.dms.dispatch.enums.*;
import com.dms.dispatch.exception.*;
import com.dms.dispatch.kafka.producer.DispatchEventProducer;
import com.dms.dispatch.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DispatchService {

    private final DispatchAttemptRepository attemptRepository;
    private final DispatchOfferRepository   offerRepository;
    private final DriverCandidateCache      driverCache;
    private final DriverScoringEngine       scoringEngine;
    private final DispatchEventProducer     eventProducer;

    @Value("${app.dispatch.auto-accept-timeout-seconds:60}")
    private int autoAcceptTimeoutSeconds;

    @Value("${app.dispatch.broadcast-timeout-seconds:120}")
    private int broadcastTimeoutSeconds;

    @Value("${app.dispatch.auto-candidates-limit:5}")
    private int autoCandidatesLimit;

    @Value("${app.dispatch.max-auto-rounds:3}")
    private int maxAutoRounds;

    // ── Inbound from Kafka (Order Service publishes dms.dispatch.requested) ─

    @Transactional
    public DispatchAttempt createAttempt(Map<String, Object> payload) {
        UUID orderId = parseUuid(str(payload, "orderId"));

        // Idempotency
        Optional<DispatchAttempt> existing = attemptRepository
                .findByOrderIdAndStatusNot(orderId, DispatchStatus.CANCELLED);
        if (existing.isPresent()) {
            log.warn("Dispatch attempt already exists for order {}", orderId);
            return existing.get();
        }

        DispatchMethod method = parseEnum(DispatchMethod.class, str(payload, "dispatchMethod"), DispatchMethod.AUTO);

        DispatchAttempt attempt = DispatchAttempt.builder()
                .orderId(orderId)
                .trackingCode(str(payload, "trackingCode"))
                .storeId(parseUuid(str(payload, "storeId")))
                .storeCode(str(payload, "storeCode"))
                .city(str(payload, "deliveryCity"))
                .orderType(str(payload, "orderType"))
                .priority(str(payload, "priority"))
                .requiresRefrigeration(parseBoolean(payload.get("isFragile"), false))
                .packageWeightKg(parseBigDecimal(payload.get("packageWeightKg")))
                .dispatchMethod(method)
                .status(DispatchStatus.PENDING)
                .build();

        attempt = attemptRepository.save(attempt);
        log.info("Dispatch attempt created: {} method={} order={}", attempt.getId(), method, attempt.getTrackingCode());

        // Immediately start processing
        processAttempt(attempt);
        return attempt;
    }

    // ── AUTO dispatch ─────────────────────────────────────────────

    @Transactional
    public void processAttempt(DispatchAttempt attempt) {
        if (attempt.getStatus().isTerminal()) return;

        attempt.setStatus(DispatchStatus.IN_PROGRESS);
        attemptRepository.save(attempt);

        switch (attempt.getDispatchMethod()) {
            case AUTO      -> runAutoRound(attempt);
            case BROADCAST -> runBroadcast(attempt);
            case MANUAL    -> {
                log.info("Manual dispatch for order {} — waiting for admin assignment", attempt.getTrackingCode());
                eventProducer.publishNeedsManualDispatch(attempt);
            }
        }
    }

    /**
     * AUTO mode: offer to best-scored driver, wait for accept/reject, then try next.
     * Runs synchronously here; the scheduler retries if driver doesn't respond.
     */
    @Transactional
    public void runAutoRound(DispatchAttempt attempt) {
        if (attempt.getRoundsCompleted() >= maxAutoRounds) {
            escalate(attempt, "Exhausted " + maxAutoRounds + " auto rounds with no acceptance");
            return;
        }

        List<DriverCandidate> ranked = rankForAttempt(attempt);
        if (ranked.isEmpty()) {
            escalate(attempt, "No available drivers in city: " + attempt.getCity());
            return;
        }

        // Skip drivers already offered in previous rounds
        Set<UUID> alreadyOffered = offerRepository.findByAttemptIdOrderBySentAtAsc(attempt.getId())
                .stream().map(DispatchOffer::getDriverId).collect(Collectors.toSet());

        List<DriverCandidate> fresh = ranked.stream()
                .filter(c -> !alreadyOffered.contains(c.getDriverId()))
                .limit(autoCandidatesLimit)
                .collect(Collectors.toList());

        if (fresh.isEmpty()) {
            escalate(attempt, "All ranked drivers have already been offered");
            return;
        }

        // Send offer to the single best candidate (sequential AUTO mode)
        DriverCandidate best = fresh.get(0);
        sendOffer(attempt, best, attempt.getRoundsCompleted() + 1, DispatchMethod.AUTO);

        attempt.setRoundsCompleted(attempt.getRoundsCompleted() + 1);
        attempt.setTotalOffersSent(attempt.getTotalOffersSent() + 1);
        attemptRepository.save(attempt);
    }

    /**
     * BROADCAST mode: send offer to all available drivers simultaneously.
     * First to accept wins.
     */
    @Transactional
    public void runBroadcast(DispatchAttempt attempt) {
        List<DriverCandidate> candidates = rankForAttempt(attempt);
        if (candidates.isEmpty()) {
            escalate(attempt, "No drivers available for broadcast in " + attempt.getCity());
            return;
        }

        LocalDateTime expires = LocalDateTime.now().plusSeconds(broadcastTimeoutSeconds);
        attempt.setBroadcastExpiresAt(expires);

        int round = attempt.getRoundsCompleted() + 1;
        for (DriverCandidate c : candidates) {
            sendOffer(attempt, c, round, DispatchMethod.BROADCAST);
        }

        attempt.setTotalOffersSent(attempt.getTotalOffersSent() + candidates.size());
        attempt.setRoundsCompleted(round);
        attemptRepository.save(attempt);

        log.info("Broadcast: {} offers sent for order {}", candidates.size(), attempt.getTrackingCode());
    }

    // ── Driver response ───────────────────────────────────────────

    @Transactional
    public void handleDriverAccepted(UUID attemptId, UUID driverId) {
        DispatchAttempt attempt = findAttempt(attemptId);
        if (attempt.getStatus().isTerminal()) {
            log.warn("Ignoring accept — attempt {} already terminal", attemptId);
            return;
        }

        DispatchOffer offer = offerRepository
                .findByAttemptIdAndDriverIdAndStatus(attemptId, driverId, OfferStatus.SENT)
                .orElseThrow(() -> new DispatchException("No open offer found for driver " + driverId));

        // Mark this offer accepted
        offerRepository.updateStatus(offer.getId(), OfferStatus.ACCEPTED, null);

        // Cancel all other open offers on this attempt (BROADCAST)
        offerRepository.cancelOpenOffers(attemptId);

        // Mark attempt as assigned
        attemptRepository.markAssigned(attemptId, DispatchStatus.ASSIGNED, driverId, LocalDateTime.now());

        // Tell Order Service to assign this driver
        eventProducer.publishDriverAssigned(attempt, offer);

        log.info("Driver {} accepted order {} (attempt {})", driverId, attempt.getTrackingCode(), attemptId);
    }

    @Transactional
    public void handleDriverRejected(UUID attemptId, UUID driverId, String reason) {
        DispatchAttempt attempt = findAttempt(attemptId);
        if (attempt.getStatus().isTerminal()) return;

        offerRepository.findByAttemptIdAndDriverIdAndStatus(attemptId, driverId, OfferStatus.SENT)
                .ifPresent(offer -> offerRepository.updateStatus(offer.getId(), OfferStatus.REJECTED, reason));

        log.info("Driver {} rejected offer for order {}: {}", driverId, attempt.getTrackingCode(), reason);

        // AUTO: immediately try the next best driver
        if (attempt.getDispatchMethod() == DispatchMethod.AUTO) {
            runAutoRound(attempt);
        }
        // BROADCAST: wait — another driver might still accept
    }

    // ── Manual assignment ─────────────────────────────────────────

    @Transactional
    public DispatchAttemptResponse manualAssign(UUID attemptId, ManualAssignRequest req, String actorId) {
        DispatchAttempt attempt = findAttempt(attemptId);

        if (attempt.getStatus().isTerminal()) {
            throw new DispatchException("Attempt is already terminal: " + attempt.getStatus());
        }

        // Cancel any open offers
        offerRepository.cancelOpenOffers(attemptId);

        attempt.setAssignedDriverId(req.getDriverId());
        attempt.setAssignedVendorId(req.getVendorId());
        attempt.setAssignedAt(LocalDateTime.now());
        attempt.setStatus(DispatchStatus.ASSIGNED);
        attempt.setCompletedAt(LocalDateTime.now());
        attempt = attemptRepository.save(attempt);

        // Synthetic offer record for audit trail
        DispatchOffer manualOffer = DispatchOffer.builder()
                .attempt(attempt)
                .orderId(attempt.getOrderId())
                .driverId(req.getDriverId())
                .driverCode(req.getDriverCode())
                .vendorId(req.getVendorId())
                .offerRound(0)
                .status(OfferStatus.ACCEPTED)
                .expiresAt(LocalDateTime.now())
                .rejectionReason("MANUAL_ASSIGNMENT")
                .build();
        offerRepository.save(manualOffer);

        eventProducer.publishDriverAssigned(attempt, manualOffer);
        log.info("Manual assignment: driver {} → order {} by {}", req.getDriverId(), attempt.getTrackingCode(), actorId);
        return DispatchAttemptResponse.from(attempt);
    }

    // ── Cancellation ──────────────────────────────────────────────

    @Transactional
    public void cancelAttempt(UUID orderId, String reason) {
        attemptRepository.findByOrderIdAndStatusNot(orderId, DispatchStatus.CANCELLED).ifPresent(attempt -> {
            if (!attempt.getStatus().isTerminal()) {
                offerRepository.cancelOpenOffers(attempt.getId());
                attemptRepository.markTerminal(attempt.getId(), DispatchStatus.CANCELLED, reason);
                log.info("Dispatch attempt cancelled for order {}: {}", orderId, reason);
            }
        });
    }

    // ── Scheduler callbacks ───────────────────────────────────────

    /**
     * Called by scheduler every 30s.
     * Expires SENT offers that have passed their timeout, then re-triggers AUTO rounds.
     */
    @Transactional
    public void processExpiredOffers() {
        int expired = offerRepository.expireOldOffers(LocalDateTime.now());
        if (expired > 0) log.info("Expired {} stale offers", expired);

        // For each attempt whose latest offer just expired, run next round
        List<DispatchAttempt> active = attemptRepository.findActiveAttempts();
        for (DispatchAttempt attempt : active) {
            List<DispatchOffer> offers = offerRepository.findByAttemptIdOrderBySentAtAsc(attempt.getId());
            boolean allResolved = offers.stream().allMatch(o -> o.getStatus() != OfferStatus.SENT);
            boolean hasOpen     = offers.stream().anyMatch(o -> o.getStatus() == OfferStatus.SENT);

            if (!hasOpen && attempt.getDispatchMethod() == DispatchMethod.AUTO) {
                log.debug("No open offers for AUTO attempt {} — running next round", attempt.getId());
                runAutoRound(attempt);
            } else if (!hasOpen && attempt.getDispatchMethod() == DispatchMethod.BROADCAST) {
                if (attempt.getBroadcastExpiresAt() != null
                        && LocalDateTime.now().isAfter(attempt.getBroadcastExpiresAt())) {
                    escalate(attempt, "Broadcast window expired with no acceptance");
                }
            }
        }
    }

    // ── Queries ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public DispatchAttemptResponse getById(UUID attemptId) {
        return DispatchAttemptResponse.from(findAttempt(attemptId));
    }

    @Transactional(readOnly = true)
    public Page<DispatchAttemptResponse> search(DispatchStatus status, String city,
                                                  LocalDateTime from, Pageable pageable) {
        return attemptRepository.searchAttempts(status, city, from, pageable)
                .map(DispatchAttemptResponse::from);
    }

    // ── Private helpers ───────────────────────────────────────────

    private void sendOffer(DispatchAttempt attempt, DriverCandidate driver, int round, DispatchMethod mode) {
        int timeoutSecs = mode == DispatchMethod.BROADCAST ? broadcastTimeoutSeconds : autoAcceptTimeoutSeconds;

        DispatchOffer offer = DispatchOffer.builder()
                .attempt(attempt)
                .orderId(attempt.getOrderId())
                .driverId(driver.getDriverId())
                .driverCode(driver.getDriverCode())
                .vendorId(driver.getVendorId())
                .offerRound(round)
                .driverScore(BigDecimal.valueOf(driver.getScore()))
                .distanceKm(BigDecimal.valueOf(driver.getDistanceKm()))
                .etaMinutes(driver.getEtaMinutes())
                .status(OfferStatus.SENT)
                .expiresAt(LocalDateTime.now().plusSeconds(timeoutSecs))
                .build();

        offerRepository.save(offer);
        eventProducer.publishOfferSent(attempt, offer, driver);
        log.debug("Offer sent to driver {} for order {} (round {})", driver.getDriverCode(), attempt.getTrackingCode(), round);
    }

    private List<DriverCandidate> rankForAttempt(DispatchAttempt attempt) {
        List<DriverCandidate> candidates = driverCache.getAvailableDrivers(attempt.getCity());
        // Store lat/lon unknown to dispatch service — use 0,0 (scoring will use distance from last known location)
        // In production these would come from store-service lookup
        return scoringEngine.rankCandidates(candidates, attempt, 0.0, 0.0);
    }

    private void escalate(DispatchAttempt attempt, String reason) {
        attemptRepository.markTerminal(attempt.getId(), DispatchStatus.ESCALATED, reason);
        eventProducer.publishEscalated(attempt, reason);
        log.warn("Dispatch ESCALATED for order {}: {}", attempt.getTrackingCode(), reason);
    }

    private DispatchAttempt findAttempt(UUID id) {
        return attemptRepository.findById(id)
                .orElseThrow(() -> new DispatchNotFoundException("Dispatch attempt not found: " + id));
    }

    // Type coercions
    private String str(Map<String, Object> m, String key) {
        Object v = m.get(key); return v != null ? v.toString() : null;
    }
    private UUID parseUuid(String s) {
        if (s == null) return null; try { return UUID.fromString(s); } catch (Exception e) { return null; }
    }
    private BigDecimal parseBigDecimal(Object v) {
        if (v == null) return null; try { return new BigDecimal(v.toString()); } catch (Exception e) { return null; }
    }
    private Boolean parseBoolean(Object v, boolean def) {
        if (v == null) return def; return Boolean.parseBoolean(v.toString());
    }
    private <E extends Enum<E>> E parseEnum(Class<E> cls, String val, E def) {
        if (val == null) return def; try { return Enum.valueOf(cls, val.toUpperCase()); } catch (Exception e) { return def; }
    }
}
