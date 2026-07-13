package com.dms.tracking.service;

import com.dms.tracking.dto.response.TrackingResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pushes real-time updates to subscribed WebSocket clients via STOMP.
 *
 * Channels:
 *   /topic/tracking/{orderId}/status    — status change events
 *   /topic/tracking/{orderId}/location  — GPS ping events
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketBroadcaster {

    private final SimpMessagingTemplate messaging;

    public void broadcastStatusChange(UUID orderId, TrackingResponse snapshot) {
        String dest = "/topic/tracking/" + orderId + "/status";
        try {
            messaging.convertAndSend(dest, snapshot);
            log.debug("WS status broadcast → {} ({})", orderId, snapshot.getOrderStatus());
        } catch (Exception e) {
            log.warn("WS broadcast failed for {}: {}", orderId, e.getMessage());
        }
    }

    public void broadcastLocation(UUID orderId,
                                   BigDecimal lat, BigDecimal lon,
                                   BigDecimal speed, BigDecimal heading,
                                   Integer etaMinutes, LocalDateTime estimatedArrival) {
        String dest = "/topic/tracking/" + orderId + "/location";
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderId",          orderId.toString());
        payload.put("latitude",         lat);
        payload.put("longitude",        lon);
        payload.put("speedKmh",         speed);
        payload.put("heading",          heading);
        payload.put("etaMinutes",       etaMinutes);
        payload.put("estimatedArrival", estimatedArrival != null ? estimatedArrival.toString() : null);
        payload.put("timestamp",        LocalDateTime.now().toString());
        try {
            messaging.convertAndSend(dest, payload);
        } catch (Exception e) {
            log.warn("WS location broadcast failed for {}: {}", orderId, e.getMessage());
        }
    }
}
