package com.dms.dispatch.service;

import com.dms.dispatch.entity.DispatchRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Scores and ranks driver candidates for a dispatch request.
 *
 * Score formula (configurable weights, sum to 1.0):
 *   score = (normalised_rating * ratingWeight)
 *         + (success_rate / 100  * successRateWeight)
 *         + (experience_bonus   * recencyWeight)
 *
 * Additional hard filters applied before scoring:
 *   - Driver must be in same city as order
 *   - If order.requiresRefrigeration → driver's vehicle must have refrigeration
 */
@Service
@Slf4j
public class DriverScoringService {

    @Value("${app.dispatch.scoring.rating-weight:0.4}")
    private double ratingWeight;

    @Value("${app.dispatch.scoring.success-rate-weight:0.4}")
    private double successRateWeight;

    @Value("${app.dispatch.scoring.recency-weight:0.2}")
    private double recencyWeight;

    @Value("${app.dispatch.candidate-pool-size:5}")
    private int candidatePoolSize;

    /**
     * Filter, score, and return top-N candidates ordered by descending score.
     */
    public List<DriverCandidate> rankCandidates(List<DriverCandidate> candidates, DispatchRequest request) {
        return candidates.stream()
                .filter(c -> passesHardFilters(c, request))
                .map(c -> { c.setScore(computeScore(c)); return c; })
                .sorted(Comparator.comparingDouble(DriverCandidate::getScore).reversed())
                .limit(candidatePoolSize)
                .collect(Collectors.toList());
    }

    // ── Scoring ───────────────────────────────────────────────────

    private double computeScore(DriverCandidate c) {
        // Normalise rating from 0–5 → 0–1
        double normRating = Math.min(c.getAvgRating(), 5.0) / 5.0;

        // Success rate already 0–100
        double normSuccess = Math.min(c.getSuccessRate(), 100.0) / 100.0;

        // Experience bonus: more deliveries → small bonus, capped at 1.0
        double experienceBonus = Math.min(c.getTotalDeliveries() / 500.0, 1.0);

        double score = (normRating * ratingWeight)
                + (normSuccess * successRateWeight)
                + (experienceBonus * recencyWeight);

        // Priority boost — CRITICAL/EXPRESS orders prefer OWN_DRIVER for reliability
        if ("OWN_DRIVER".equals(c.getDriverType())) {
            score = Math.min(score * 1.05, 1.0);   // 5% boost, capped
        }

        log.debug("Driver {} scored {:.4f} (rating={}, success={}%, exp={})",
                c.getDriverCode(), score, c.getAvgRating(), c.getSuccessRate(), c.getTotalDeliveries());

        return score;
    }

    // ── Hard filters ──────────────────────────────────────────────

    private boolean passesHardFilters(DriverCandidate c, DispatchRequest r) {
        // Refrigeration requirement
        if (Boolean.TRUE.equals(r.getRequiresRefrigeration())
                && !Boolean.TRUE.equals(c.getHasRefrigeration())) {
            log.debug("Driver {} filtered out — no refrigeration", c.getDriverCode());
            return false;
        }
        // City match (soft — can be overridden for CRITICAL priority)
        if (r.getCity() != null && c.getCity() != null
                && !r.getCity().equalsIgnoreCase(c.getCity())
                && r.getPriority() != com.dms.dispatch.enums.Priority.CRITICAL) {
            log.debug("Driver {} filtered out — city mismatch ({} vs {})", c.getDriverCode(), c.getCity(), r.getCity());
            return false;
        }
        return true;
    }
}
