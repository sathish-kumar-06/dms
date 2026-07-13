package com.dms.driver.service;

import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed live location store.
 *
 * Key pattern:  driver:location:{driverId}
 * TTL:          configurable (default 5 min — driver considered offline after)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DriverLocationStore {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.location.ttl-seconds:300}")
    private long ttlSeconds;

    private static final String KEY_PREFIX = "driver:location:";

    // ── Write ─────────────────────────────────────────────

    public void updateLocation(UUID driverId, BigDecimal latitude, BigDecimal longitude,
                               BigDecimal speedKmh, BigDecimal heading, UUID orderId) {
        try {
            LiveLocation loc = LiveLocation.builder()
                    .driverId(driverId.toString())
                    .latitude(latitude)
                    .longitude(longitude)
                    .speedKmh(speedKmh)
                    .heading(heading)
                    .orderId(orderId != null ? orderId.toString() : null)
                    .updatedAt(LocalDateTime.now().toString())
                    .build();

            String json = objectMapper.writeValueAsString(loc);
            redisTemplate.opsForValue().set(key(driverId), json, ttlSeconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("Failed to update live location for driver {}: {}", driverId, e.getMessage());
        }
    }

    // ── Read ──────────────────────────────────────────────

    public Optional<LiveLocation> getLocation(UUID driverId) {
        try {
            String json = redisTemplate.opsForValue().get(key(driverId));
            if (json == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(json, LiveLocation.class));
        } catch (Exception e) {
            log.warn("Failed to read location for driver {}: {}", driverId, e.getMessage());
            return Optional.empty();
        }
    }

    public boolean isOnline(UUID driverId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key(driverId)));
    }

    // ── Evict ─────────────────────────────────────────────

    public void removeLocation(UUID driverId) {
        redisTemplate.delete(key(driverId));
    }

    private String key(UUID driverId) {
        return KEY_PREFIX + driverId;
    }

    // ── DTO ───────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class LiveLocation {
        private String driverId;
        private BigDecimal latitude;
        private BigDecimal longitude;
        private BigDecimal speedKmh;
        private BigDecimal heading;
        private String orderId;
        private String updatedAt;
    }
}
