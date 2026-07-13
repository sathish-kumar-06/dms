package com.dms.dispatch.service;

import com.dms.dispatch.entity.DispatchAttempt;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Ranks available drivers for a given order using a weighted composite score:
 *
 *   score = (normalised_rating  × ratingWeight)
 *         + (normalised_distance × distanceWeight)   ← inverted: closer = higher
 *         + (success_rate / 100  × successRateWeight)
 *
 * All weights are configurable in application.yml.
 * Priority orders get a 20 % bonus for drivers with avg_rating ≥ 4.5.
 */
@Component
@Slf4j
public class DriverScoringEngine {

    @Value("${app.dispatch.score.rating-weight:0.4}")
    private double ratingWeight;

    @Value("${app.dispatch.score.distance-weight:0.4}")
    private double distanceWeight;

    @Value("${app.dispatch.score.success-rate-weight:0.2}")
    private double successRateWeight;

    /**
     * Score and rank candidates. Excludes ineligible drivers (refrigeration, weight).
     * Returns list ordered best-first.
     */
    public List<DriverCandidate> rankCandidates(List<DriverCandidate> candidates,
                                                 DispatchAttempt attempt,
                                                 double storeLat, double storeLon) {
        // Filter out drivers that cannot physically fulfil the order
        List<DriverCandidate> eligible = candidates.stream()
                .filter(c -> canFulfil(c, attempt))
                .collect(Collectors.toList());

        if (eligible.isEmpty()) return List.of();

        // Compute haversine distance from each driver to the store
        eligible.forEach(c -> {
            if (c.getLatitude() != null && c.getLongitude() != null) {
                c.setDistanceKm(haversineKm(
                        c.getLatitude().doubleValue(), c.getLongitude().doubleValue(),
                        storeLat, storeLon));
                c.setEtaMinutes(estimateEtaMinutes(c.getDistanceKm()));
            } else {
                c.setDistanceKm(99.0);  // unknown → deprioritise
                c.setEtaMinutes(60);
            }
        });

        // Normalise distance: max distance in pool = 0 score, 0 km = 1 score
        double maxDist = eligible.stream().mapToDouble(DriverCandidate::getDistanceKm).max().orElse(1.0);
        maxDist = maxDist == 0 ? 1.0 : maxDist;

        boolean isHighPriority = "HIGH".equals(attempt.getPriority())
                              || "CRITICAL".equals(attempt.getPriority());

        for (DriverCandidate c : eligible) {
            double ratingScore     = c.getAvgRating() / 5.0;
            double distanceScore   = 1.0 - (c.getDistanceKm() / maxDist);
            double successScore    = c.getSuccessRate() / 100.0;

            double score = ratingScore   * ratingWeight
                         + distanceScore * distanceWeight
                         + successScore  * successRateWeight;

            // High-priority bonus for top-rated drivers
            if (isHighPriority && c.getAvgRating() >= 4.5) score *= 1.2;

            c.setScore(Math.min(score, 1.0));
        }

        eligible.sort(Comparator.comparingDouble(DriverCandidate::getScore).reversed());

        log.debug("Scored {} eligible drivers for order {}, top: {} ({:.4f})",
                eligible.size(), attempt.getTrackingCode(),
                eligible.get(0).getDriverCode(), eligible.get(0).getScore());

        return eligible;
    }

    // ── Private helpers ───────────────────────────────────────────

    private boolean canFulfil(DriverCandidate c, DispatchAttempt attempt) {
        if (Boolean.TRUE.equals(attempt.getRequiresRefrigeration()) && !c.isHasRefrigeration()) {
            return false;
        }
        if (attempt.getPackageWeightKg() != null
                && c.getMaxPayloadKg() > 0
                && attempt.getPackageWeightKg().doubleValue() > c.getMaxPayloadKg()) {
            return false;
        }
        return true;
    }

    /**
     * Haversine formula — returns km between two lat/lon points.
     */
    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                 + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                 * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /**
     * Rough ETA: assume 30 km/h average in urban environments.
     */
    private int estimateEtaMinutes(double distanceKm) {
        return (int) Math.ceil(distanceKm / 30.0 * 60.0);
    }
}
