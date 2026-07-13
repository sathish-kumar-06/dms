package com.dms.dispatch.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Redis hash: driver:available:{city} → Map<driverId, DriverCandidateJson>
 *
 * Populated by:
 *   - dms.driver.events  (availability changed → ONLINE adds, OFFLINE removes)
 *
 * This avoids an HTTP call to Driver Service on every dispatch.
 * TTL of 10 min — driver assumed offline if no heartbeat.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DriverCandidateCache {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    private static final String PREFIX = "driver:available:";
    private static final long TTL_MINUTES = 10;

    public void upsertDriver(String city, DriverCandidate candidate) {
        if (city == null) return;
        try {
            String key   = PREFIX + city.toLowerCase();
            String value = objectMapper.writeValueAsString(candidate);
            redis.opsForHash().put(key, candidate.getDriverId().toString(), value);
            redis.expire(key, TTL_MINUTES, TimeUnit.MINUTES);
        } catch (Exception e) {
            log.warn("Failed to cache driver {}: {}", candidate.getDriverId(), e.getMessage());
        }
    }

    public void removeDriver(String city, UUID driverId) {
        if (city == null) return;
        redis.opsForHash().delete(PREFIX + city.toLowerCase(), driverId.toString());
    }

    public List<DriverCandidate> getAvailableDrivers(String city) {
        if (city == null) return List.of();
        try {
            Map<Object, Object> entries = redis.opsForHash().entries(PREFIX + city.toLowerCase());
            return entries.values().stream()
                    .map(v -> {
                        try { return objectMapper.readValue(v.toString(), DriverCandidate.class); }
                        catch (Exception e) { return null; }
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("Failed to read driver cache for city {}: {}", city, e.getMessage());
            return List.of();
        }
    }

    public boolean hasDriver(String city, UUID driverId) {
        if (city == null) return false;
        return Boolean.TRUE.equals(redis.opsForHash().hasKey(PREFIX + city.toLowerCase(), driverId.toString()));
    }
}
