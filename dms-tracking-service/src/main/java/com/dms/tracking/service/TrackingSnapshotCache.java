package com.dms.tracking.service;

import com.dms.tracking.entity.OrderTrackingSnapshot;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Redis key: tracking:snapshot:{orderId}     → full snapshot JSON
 *            tracking:code:{trackingCode}    → orderId (for code lookups)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TrackingSnapshotCache {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    @Value("${app.tracking.snapshot-ttl-seconds:600}")
    private long ttlSeconds;

    private static final String SNAPSHOT_PREFIX = "tracking:snapshot:";
    private static final String CODE_PREFIX      = "tracking:code:";

    public void put(OrderTrackingSnapshot snap) {
        try {
            String json = objectMapper.writeValueAsString(snap);
            String key  = SNAPSHOT_PREFIX + snap.getOrderId();
            redis.opsForValue().set(key, json, ttlSeconds, TimeUnit.SECONDS);
            // code → orderId index (longer TTL — codes don't expire)
            redis.opsForValue().set(CODE_PREFIX + snap.getTrackingCode(),
                    snap.getOrderId().toString(), ttlSeconds * 6, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("Failed to cache snapshot {}: {}", snap.getOrderId(), e.getMessage());
        }
    }

    public Optional<OrderTrackingSnapshot> getByOrderId(UUID orderId) {
        return get(SNAPSHOT_PREFIX + orderId);
    }

    public Optional<OrderTrackingSnapshot> getByTrackingCode(String code) {
        try {
            String orderIdStr = redis.opsForValue().get(CODE_PREFIX + code);
            if (orderIdStr == null) return Optional.empty();
            return get(SNAPSHOT_PREFIX + orderIdStr);
        } catch (Exception e) {
            log.warn("Cache miss for code {}: {}", code, e.getMessage());
            return Optional.empty();
        }
    }

    public void evict(UUID orderId) {
        redis.delete(SNAPSHOT_PREFIX + orderId);
    }

    private Optional<OrderTrackingSnapshot> get(String key) {
        try {
            String json = redis.opsForValue().get(key);
            if (json == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(json, OrderTrackingSnapshot.class));
        } catch (Exception e) {
            log.warn("Cache deserialize error: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
