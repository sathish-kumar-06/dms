package com.dms.tracking.service;

import com.dms.tracking.dto.response.TrackingResponse;
import com.dms.tracking.entity.*;
import com.dms.tracking.enums.TrackingEventType;
import com.dms.tracking.exception.TrackingNotFoundException;
import com.dms.tracking.kafka.producer.TrackingEventProducer;
import com.dms.tracking.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrackingService {

    private final OrderTrackingSnapshotRepository snapshotRepository;
    private final TrackingEventRepository         eventRepository;
    private final TrackingSnapshotCache           cache;
    private final EtaCalculator                   etaCalculator;
    private final TrackingEventProducer           producer;
    private final WebSocketBroadcaster            broadcaster;

    @Value("${app.tracking.stale-location-seconds:300}")
    private int staleLocationSeconds;

    @Value("${app.tracking.public-url:https://track.dms.com}")
    private String publicUrl;

    // ── Order lifecycle (fed by dms.order.status.changed) ────────

    @Transactional
    public void onOrderStatusChanged(Map<String, Object> event) {
        String status      = str(event, "status");
        String orderIdStr  = str(event, "orderId");
        String code        = str(event, "trackingCode");
        if (orderIdStr == null || status == null) return;

        UUID orderId = UUID.fromString(orderIdStr);

        OrderTrackingSnapshot snap = snapshotRepository.findByOrderId(orderId)
                .orElseGet(() -> {
                    // First time we see this order — create the snapshot
                    OrderTrackingSnapshot s = OrderTrackingSnapshot.builder()
                            .orderId(orderId)
                            .trackingCode(code != null ? code : orderIdStr)
                            .orderStatus(status)
                            .build();
                    return s;
                });

        String prevStatus = snap.getOrderStatus();
        snap.setOrderStatus(status);

        // Hydrate driver info if present
        String driverIdStr = str(event, "driverId");
        if (driverIdStr != null) {
            snap.setDriverId(UUID.fromString(driverIdStr));
            snap.setDriverName(str(event, "driverName"));
            snap.setDriverPhone(str(event, "driverPhone"));
        }

        // Hydrate destination on first creation
        if (snap.getDestLat() == null && event.get("destLat") != null) {
            snap.setDestLat(parseBD(event.get("destLat")));
            snap.setDestLon(parseBD(event.get("destLon")));
            snap.setDestAddress(str(event, "destAddress"));
        }
        if (snap.getStoreLat() == null && event.get("storeLat") != null) {
            snap.setStoreLat(parseBD(event.get("storeLat")));
            snap.setStoreLon(parseBD(event.get("storeLon")));
        }

        // Milestone timestamps
        switch (status) {
            case "PICKED_UP"         -> snap.setPickedUpAt(LocalDateTime.now());
            case "IN_TRANSIT"        -> snap.setInTransitAt(LocalDateTime.now());
            case "NEAR_DESTINATION"  -> snap.setNearDestinationAt(LocalDateTime.now());
            case "DELIVERED"         -> snap.setDeliveredAt(LocalDateTime.now());
        }

        snap = snapshotRepository.save(snap);
        cache.put(snap);

        // Append to event log
        appendEvent(snap, TrackingEventType.STATUS_CHANGED,
                buildStatusDescription(status),
                null, null, null, null);

        // Push to WebSocket subscribers on this order
        broadcaster.broadcastStatusChange(orderId, TrackingResponse.from(snap, publicUrl));

        log.info("Tracking status updated: {} → {}", code, status);
    }

    // ── Location pings (fed by dms.driver.location) ───────────────

    @Transactional
    public void onDriverLocationUpdate(Map<String, Object> event) {
        String driverIdStr = str(event, "driverId");
        if (driverIdStr == null) return;
        UUID driverId = UUID.fromString(driverIdStr);

        BigDecimal lat     = parseBD(event.get("latitude"));
        BigDecimal lon     = parseBD(event.get("longitude"));
        BigDecimal speed   = parseBD(event.get("speedKmh"));
        BigDecimal heading = parseBD(event.get("heading"));
        if (lat == null || lon == null) return;

        // Bulk update in DB
        snapshotRepository.updateDriverLocation(driverId, lat, lon, speed, heading);

        // Update cache + recalc ETA per active order
        List<OrderTrackingSnapshot> activeSnaps = snapshotRepository.findActiveByDriver(driverId);
        for (OrderTrackingSnapshot snap : activeSnaps) {
            snap.setDriverLat(lat);
            snap.setDriverLon(lon);
            snap.setDriverSpeedKmh(speed);
            snap.setDriverHeading(heading);
            snap.setDriverLocationAt(LocalDateTime.now());

            // Recalculate ETA
            EtaCalculator.EtaResult eta = etaCalculator.calculate(snap);
            boolean etaChanged = false;
            if (eta != null) {
                int prev = snap.getEtaMinutes() != null ? snap.getEtaMinutes() : -1;
                snap.setEtaMinutes(eta.etaMinutes());
                snap.setEstimatedArrival(eta.estimatedArrival());
                snap.setEtaUpdatedAt(LocalDateTime.now());
                etaChanged = Math.abs(eta.etaMinutes() - prev) >= 2; // only log significant changes
            }

            snapshotRepository.save(snap);
            cache.put(snap);

            // Persist location ping to event log
            appendEvent(snap, TrackingEventType.LOCATION_UPDATED,
                    null, lat, lon,
                    eta != null ? eta.etaMinutes() : null,
                    eta != null ? eta.estimatedArrival() : null);

            // If ETA changed materially, append ETA event and push WS
            if (etaChanged) {
                appendEvent(snap, TrackingEventType.ETA_UPDATED,
                        "Estimated arrival updated",
                        null, null,
                        eta.etaMinutes(), eta.estimatedArrival());
            }

            // Push location update to WebSocket subscribers
            broadcaster.broadcastLocation(snap.getOrderId(),
                    lat, lon, speed, heading,
                    snap.getEtaMinutes(), snap.getEstimatedArrival());
        }
    }

    // ── Public reads ──────────────────────────────────────────────

    @Transactional(readOnly = true)
    public TrackingResponse getByOrderId(UUID orderId) {
        return TrackingResponse.from(
                cache.getByOrderId(orderId)
                    .orElseGet(() -> snapshotRepository.findByOrderId(orderId)
                        .orElseThrow(() -> new TrackingNotFoundException("Order not found: " + orderId))),
                publicUrl);
    }

    @Transactional(readOnly = true)
    public TrackingResponse getByTrackingCode(String code) {
        return TrackingResponse.from(
                cache.getByTrackingCode(code)
                    .orElseGet(() -> snapshotRepository.findByTrackingCode(code)
                        .orElseThrow(() -> new TrackingNotFoundException("Tracking code not found: " + code))),
                publicUrl);
    }

    @Transactional(readOnly = true)
    public List<TrackingEvent> getTimeline(UUID orderId) {
        return eventRepository.findTimelineByOrderId(orderId);
    }

    @Transactional(readOnly = true)
    public List<TrackingEvent> getRoutePings(UUID orderId, int limit) {
        return eventRepository.findLocationPings(orderId, PageRequest.of(0, limit));
    }

    // ── Helpers ───────────────────────────────────────────────────

    private void appendEvent(OrderTrackingSnapshot snap, TrackingEventType type,
                              String description,
                              BigDecimal lat, BigDecimal lon,
                              Integer etaMinutes, LocalDateTime estimatedArrival) {
        TrackingEvent evt = TrackingEvent.builder()
                .orderId(snap.getOrderId())
                .trackingCode(snap.getTrackingCode())
                .eventType(type)
                .orderStatus(snap.getOrderStatus())
                .description(description)
                .latitude(lat)
                .longitude(lon)
                .etaMinutes(etaMinutes)
                .estimatedArrival(estimatedArrival)
                .build();
        eventRepository.save(evt);
    }

    private String buildStatusDescription(String status) {
        return switch (status) {
            case "OMS_RECEIVED"       -> "Order received and confirmed";
            case "STORE_NOTIFIED"     -> "Store has been notified";
            case "PACKAGE_READY"      -> "Package is ready for pickup";
            case "READY_TO_DISPATCH"  -> "Looking for a driver";
            case "DRIVER_ASSIGNED"    -> "Driver assigned to your order";
            case "DRIVER_ACCEPTED"    -> "Driver is on the way to pick up";
            case "PICKUP_IN_PROGRESS" -> "Driver is heading to the store";
            case "PICKED_UP"          -> "Your package has been picked up";
            case "IN_TRANSIT"         -> "Your order is on the way";
            case "NEAR_DESTINATION"   -> "Driver is nearby — get ready!";
            case "DELIVERED"          -> "Your order has been delivered";
            case "DELIVERY_FAILED"    -> "Delivery attempt was unsuccessful";
            case "RESCHEDULED"        -> "Delivery rescheduled";
            case "CANCELLED"          -> "Order has been cancelled";
            case "RETURNED_TO_STORE"  -> "Package returned to store";
            default -> status;
        };
    }

    private String str(Map<String, Object> m, String k) {
        Object v = m.get(k); return v != null ? v.toString() : null;
    }
    private BigDecimal parseBD(Object v) {
        if (v == null) return null;
        try { return new BigDecimal(v.toString()); } catch (Exception e) { return null; }
    }
}
