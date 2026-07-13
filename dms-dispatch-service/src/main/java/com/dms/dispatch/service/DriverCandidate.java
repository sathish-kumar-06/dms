package com.dms.dispatch.service;

import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Snapshot of an available driver, hydrated from the dms.driver.events Kafka topic
 * or from a direct in-memory cache. Used by the scoring engine.
 */
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class DriverCandidate {

    private UUID driverId;
    private String driverCode;
    private String driverType;   // OWN_DRIVER | VENDOR_DRIVER
    private UUID vendorId;

    // Location (from Redis live location or last known)
    private BigDecimal latitude;
    private BigDecimal longitude;

    // Attributes for scoring
    private double avgRating;          // 0.0 – 5.0
    private double successRate;        // 0.0 – 100.0
    private boolean hasRefrigeration;
    private double maxPayloadKg;

    // Computed during scoring
    private double distanceKm;
    private int etaMinutes;
    private double score;              // final composite score
}
